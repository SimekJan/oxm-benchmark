package cz.cuni.mff.simekjan.generator;

import cz.cuni.mff.simekjan.application.column.ColumnEntity;
import cz.cuni.mff.simekjan.application.column.ColumnConfigurationValidator;
import cz.cuni.mff.simekjan.application.column.ColumnValueShareDistribution;
import cz.cuni.mff.simekjan.application.dataset.DatasetEntity;
import cz.cuni.mff.simekjan.application.relationship.RelationshipEntity;
import cz.cuni.mff.simekjan.application.table.TableEntity;
import cz.cuni.mff.simekjan.generator.exporter.DataExporter;
import cz.cuni.mff.simekjan.model.ColumnDatatype;
import cz.cuni.mff.simekjan.model.GenerateBenchmarkCommand.FormatsEnum;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

import static cz.cuni.mff.simekjan.model.RelationshipType.*;

/**
 * Generates records from dataset metadata and coordinates their serialization.
 * Every table is split into row batches; all batches are generated concurrently by a shared worker pool.
 */
@Service
public class DatasetGenerator {

    private static final int BATCH_SIZE = 1000;
    private static final long SEED = 42L;

    // TODO: Replace this fixed fan-out with a distribution-aware relationship strategy.
    private static final int MANY_TO_MANY_LINKS_PER_SOURCE = 3;

    private final Map<FormatsEnum, DataExporter> exporters;
    private final GeneratorWorkerPool pool;

    public DatasetGenerator(List<DataExporter> exporters, GeneratorWorkerPool pool) {
        Map<FormatsEnum, DataExporter> exportersByFormat =
            new EnumMap<>(FormatsEnum.class);
        for (DataExporter exporter : exporters) {
            DataExporter previous = exportersByFormat.putIfAbsent(exporter.getFormat(), exporter);
            if (previous != null) {
                throw new IllegalStateException("Multiple data exporters registered for " + exporter.getFormat());
            }
        }
        this.exporters = Map.copyOf(exportersByFormat);
        this.pool = pool;
    }

    /**
     * Main entry point for generating dataset records and serializing them to the specified format.
     *
     * @param dataset The dataset metadata to generate records for.
     * @param formats The serialization formats to use.
     */
    public void generate(DatasetEntity dataset, List<FormatsEnum> formats) {

        if (formats.isEmpty()) {
            throw new IllegalArgumentException("No formats specified for data export");
        }

        List<DataExporter> selectedExporters = formats.stream()
            .map(format -> {
                DataExporter exporter = this.exporters.get(format);
                if (exporter == null) {
                    throw new IllegalArgumentException("No data exporter registered for " + format);
                }
                return exporter;
            })
            .toList();

        IdGenerator idGenerator = new IdGenerator(SEED, dataset.getTables().stream()
            .map(table -> new IdGenerator.Table(table.getName(), rowCount(table)))
            .toList());

        // Entities are read only here; tasks receive plain copies and never touch JPA entities.
        List<Runnable> tasks = new ArrayList<>();
        for (TableEntity table : dataset.getTables()) {
            tasks.addAll(createTableTasks(table, dataset, selectedExporters, idGenerator));
        }

        Set<String> outputNames = new HashSet<>();
        dataset.getTables().forEach(table -> outputNames.add(table.getName()));
        for (RelationshipEntity relationship : dataset.getRelationships()) {
            if (relationship.getRelationshipType() == MANY_TO_MANY) {
                if (!outputNames.add(relationship.getName())) {
                    throw new IllegalStateException("Duplicate generated table name: " + relationship.getName());
                }
                tasks.addAll(createRelationshipTasks(relationship, dataset, selectedExporters, idGenerator));
            }
        }

        pool.runAll(tasks);
    }

    private static int rowCount(TableEntity table) {
        return table.getNumberOfRows() == null ? 0 : table.getNumberOfRows();
    }

    /**
     * Splits a table into row batches and creates one generation task per batch.
     */
    private List<Runnable> createTableTasks(TableEntity table, DatasetEntity dataset,
                                            List<DataExporter> exporters, IdGenerator idGenerator) {
        List<ColumnSpec> columns = createColumnSpecs(table, dataset);
        int totalRows = rowCount(table);

        List<Runnable> tasks = new ArrayList<>();
        int batchNumber = 0;
        for (int firstRow = 0; firstRow < totalRows; firstRow += BATCH_SIZE) {
            int batchRows = Math.min(BATCH_SIZE, totalRows - firstRow);
            tasks.add(new BatchTask(table.getName(), batchNumber++, firstRow, batchRows, columns, exporters, idGenerator));
        }
        return tasks;
    }

    private List<Runnable> createRelationshipTasks(RelationshipEntity relationship, DatasetEntity dataset,
                                                   List<DataExporter> exporters, IdGenerator idGenerator) {
        ColumnEntity source = relationship.getSourceColumn();
        ColumnEntity target = relationship.getTargetColumn();
        for (ColumnEntity column : List.of(source, target)) {
            if (!column.isPartOfKey() || createForeignKeys(column.getTable(), dataset).containsKey(column)) {
                throw new IllegalStateException("Relationship " + relationship.getName()
                    + " must reference generated key columns: " + column.getName());
            }
        }

        int sourceRows = rowCount(source.getTable());
        int targetRows = rowCount(target.getTable());
        boolean excludeSelf = source.getTable().equals(target.getTable()) && !relationship.isAllowSelfLinks();
        int eligibleTargetRows = Math.max(0, targetRows - (excludeSelf ? 1 : 0));
        int linksPerSource = Math.min(MANY_TO_MANY_LINKS_PER_SOURCE, eligibleTargetRows);
        List<Runnable> tasks = new ArrayList<>();
        if (linksPerSource == 0) {
            return tasks;
        }
        for (int firstRow = 0, batchNumber = 0; firstRow < sourceRows; batchNumber++) {
            int batchRows = Math.min(BATCH_SIZE, sourceRows - firstRow);
            tasks.add(new RelationshipBatchTask(relationship.getName(), batchNumber, firstRow, batchRows,
                source.getTable().getName(), target.getTable().getName(), targetRows, linksPerSource,
                excludeSelf,
                source.getTable().getName() + ((source == target) ? "_from_" : "_") + source.getName(),
                target.getTable().getName() + ((source == target) ? "_to_" : "_") + target.getName(),
                source.getDatatype(), target.getDatatype(), exporters, idGenerator));
            firstRow += batchRows;
        }
        return tasks;
    }

    private static List<ColumnSpec> createColumnSpecs(TableEntity table, DatasetEntity dataset) {
        Map<ColumnEntity, ForeignKey> foreignKeys = createForeignKeys(table, dataset);

        List<ColumnSpec> specs = new ArrayList<>();
        for (ColumnEntity column : table.getColumns()) {
            ForeignKey foreignKey = foreignKeys.get(column);
            ColumnValueShareDistribution valueShareDistribution =
                ColumnConfigurationValidator.validateForGeneration(column, foreignKey != null);
            if (foreignKey != null) {
                ColumnEntity referenced = foreignKey.referenced();
                int referencedRows = rowCount(referenced.getTable());
                if (rowCount(table) > 0 && referencedRows <= 0) {
                    throw new IllegalStateException("No referenced rows for column " + column.getName());
                }
                boolean selfReference = referenced.getTable().equals(table);
                if (selfReference && !foreignKey.allowSelfLinks() && referencedRows == 1
                    && rowCount(table) > 0 && !column.isOptional()) {
                    throw new IllegalStateException("Self-referential relationship "
                        + foreignKey.relationshipName() + " has no eligible target for required column "
                        + column.getName());
                }
                if (foreignKey.unique()) {
                    if (!referenced.isPartOfKey()
                        || createForeignKeys(referenced.getTable(), dataset).containsKey(referenced)) {
                        throw new IllegalStateException("One-to-one relationship " + foreignKey.relationshipName()
                            + " must reference a generated key column: " + referenced.getName());
                    }
                    if (rowCount(table) > referencedRows) {
                        throw new IllegalStateException("Not enough referenced rows for one-to-one relationship "
                            + foreignKey.relationshipName());
                    }
                }
                specs.add(new ColumnSpec(column.getName(), column.getDatatype(),
                    foreignKey.unique() ? ColumnKind.UNIQUE_FOREIGN_KEY : ColumnKind.FOREIGN_KEY,
                    referenced.getTable().getName(), referencedRows, null, null, null, null,
                    selfReference, foreignKey.allowSelfLinks()));
            } else if (column.isPartOfKey()) {
                specs.add(new ColumnSpec(column.getName(), column.getDatatype(), ColumnKind.OWN_ID, null, 0,
                    null, null, null, null, false, false));
            } else {
                boolean distributedString = column.getDatatype() == ColumnDatatype.STRING
                    && column.getDiscreteFunctionDistribution() != null;
                List<String> stringValues = distributedString
                    ? new DataProvider(batchSeed(table.getName(), 0) ^ (column.getName().hashCode() * 0x94D049BB133111EBL))
                        .generateDistinctStrings(column.getName(), column.getRegexPattern(), column.getNumberOfUniqueValues())
                    : null;
                NumericDistribution distribution = distributedString
                    ? NumericDistribution.forIndices(column.getDiscreteFunctionDistribution(), stringValues.size())
                    : NumericDistribution.from(column.getFunctionDistribution(), column.getDatatype());
                specs.add(new ColumnSpec(column.getName(), column.getDatatype(), ColumnKind.VALUE, null, 0,
                    column.getRegexPattern(), distribution, valueShareDistribution, stringValues, false, false));
            }
        }
        return specs;
    }

    private static @NonNull Map<ColumnEntity, ForeignKey> createForeignKeys(TableEntity table, DatasetEntity dataset) {
        Map<ColumnEntity, ForeignKey> foreignKeys = new HashMap<>();
        for (RelationshipEntity relationship : dataset.getRelationships()) {
            ColumnEntity dependent;
            ColumnEntity referenced;
            if (relationship.getRelationshipType() == MANY_TO_ONE || relationship.getRelationshipType() == ONE_TO_ONE) {
                dependent = relationship.getSourceColumn();
                referenced = relationship.getTargetColumn();
            } else if (relationship.getRelationshipType() == ONE_TO_MANY) {
                dependent = relationship.getTargetColumn();
                referenced = relationship.getSourceColumn();
            } else {
                continue;
            }
            if (!dependent.getTable().equals(table)) {
                continue;
            }
            if (dependent.getDatatype() != referenced.getDatatype()) {
                throw new IllegalStateException("Mismatched column types in relationship " + relationship.getName());
            }
            if (foreignKeys.put(dependent, new ForeignKey(referenced, relationship.getRelationshipType() == ONE_TO_ONE,
                relationship.getName(), relationship.isAllowSelfLinks())) != null) {
                throw new IllegalStateException("Multiple dependencies for column " + dependent.getName());
            }
        }
        return foreignKeys;
    }

    /**
     * Placeholder selection of the referenced row for a foreign key (many-to-one): a uniformly random row
     * of the referenced table. To be replaced by a distribution-aware strategy in the future.
     */
    static long pickReferencedRow(SplittableRandom random, long referencedRows) {
        return random.nextLong(referencedRows);
    }

    static long pickReferencedRow(SplittableRandom random, long referencedRows, long sourceRow) {
        long referencedRow = random.nextLong(referencedRows - 1);
        return referencedRow >= sourceRow ? referencedRow + 1 : referencedRow;
    }

    private static Object idValue(long id, ColumnDatatype datatype) {
        return switch (datatype) {
            case INTEGER -> Math.toIntExact(id);
            case STRING -> Long.toString(id);
            default -> throw new IllegalStateException("Unsupported datatype for ID column: " + datatype);
        };
    }

    private enum ColumnKind {
        VALUE, OWN_ID, FOREIGN_KEY, UNIQUE_FOREIGN_KEY
    }

    private record ForeignKey(ColumnEntity referenced, boolean unique, String relationshipName, boolean allowSelfLinks) {
    }

    private record ColumnSpec(String name, ColumnDatatype datatype, ColumnKind kind,
                              String referencedTable, long referencedRows, String regexPattern,
                              NumericDistribution distribution, ColumnValueShareDistribution valueShareDistribution,
                              List<String> stringValues, boolean selfReference, boolean allowSelfLinks) {
    }

    /**
     * Generates one row batch of a table and writes it to every exporter as a separate file
     * named after the table and the batch number.
     */
    private record BatchTask(String tableName, int batchNumber, int firstRow, int rowCount, List<ColumnSpec> columns,
                             List<DataExporter> exporters, IdGenerator idGenerator) implements Runnable {

        @Override
        public void run() {
            long batchSeed = batchSeed(tableName, batchNumber);
            DataProvider dataProvider = new DataProvider(batchSeed);
            SplittableRandom foreignKeyRandom = new SplittableRandom(batchSeed);

            List<List<Object>> rows = new ArrayList<>(rowCount);
            for (int i = 0; i < rowCount; i++) {
                long rowNumber = (long) firstRow + i;
                List<Object> row = new ArrayList<>(columns.size());
                for (ColumnSpec column : columns) {
                    row.add(switch (column.kind()) {
                        case OWN_ID -> idValue(idGenerator.getId(tableName, rowNumber), column.datatype());
                        case FOREIGN_KEY -> foreignKeyValue(column, rowNumber, foreignKeyRandom, idGenerator);
                        case UNIQUE_FOREIGN_KEY -> uniqueForeignKeyValue(column, rowNumber, idGenerator);
                        case VALUE -> column.valueShareDistribution() != null
                            ? dataProvider.generateValueShare(column.valueShareDistribution())
                            : column.stringValues() != null
                            ? dataProvider.generateDistributedString(column.stringValues(), column.distribution())
                            : generateValue(dataProvider, column.datatype(), column.regexPattern(),
                                column.distribution());
                    });
                }
                rows.add(row);
            }

            exportBatch(tableName, batchNumber, columns.stream().map(ColumnSpec::name).toList(), rows, exporters);
        }
    }

    private static Object foreignKeyValue(ColumnSpec column, long sourceRow, SplittableRandom random,
                                          IdGenerator idGenerator) {
        long referencedRow;
        if (column.selfReference() && !column.allowSelfLinks()) {
            if (column.referencedRows() <= 1) {
                return null;
            }
            referencedRow = pickReferencedRow(random, column.referencedRows(), sourceRow);
        } else {
            referencedRow = pickReferencedRow(random, column.referencedRows());
        }
        return idValue(idGenerator.getId(column.referencedTable(), referencedRow), column.datatype());
    }

    private static Object uniqueForeignKeyValue(ColumnSpec column, long sourceRow, IdGenerator idGenerator) {
        long referencedRow = sourceRow;
        if (column.selfReference() && !column.allowSelfLinks()) {
            if (column.referencedRows() <= 1) {
                return null;
            }
            referencedRow = (sourceRow + 1) % column.referencedRows();
        }
        return idValue(idGenerator.getId(column.referencedTable(), referencedRow), column.datatype());
    }

    private record RelationshipBatchTask(String tableName, int batchNumber, int firstRow, int rowCount,
                                         String sourceTable, String targetTable, int targetRows, int linksPerSource,
                                         boolean excludeSelf,
                                         String sourceColumn, String targetColumn,
                                         ColumnDatatype sourceDatatype, ColumnDatatype targetDatatype,
                                         List<DataExporter> exporters, IdGenerator idGenerator) implements Runnable {
        @Override
        public void run() {
            SplittableRandom random = new SplittableRandom(batchSeed(tableName, batchNumber));
            List<List<Object>> rows = new ArrayList<>(rowCount * linksPerSource);
            for (int i = 0; i < rowCount; i++) {
                long sourceRow = (long) firstRow + i;
                Object sourceId = idValue(idGenerator.getId(sourceTable, sourceRow), sourceDatatype);
                Set<Long> selected = new HashSet<>();
                // Floyd's sampling algorithm chooses distinct targets without allocating the whole target range.
                long eligibleTargetRows = excludeSelf ? (long) targetRows - 1 : targetRows;
                for (long j = eligibleTargetRows - linksPerSource; j < eligibleTargetRows; j++) {
                    long targetRow = random.nextLong(j + 1);
                    if (!selected.add(targetRow)) {
                        targetRow = j;
                        selected.add(targetRow);
                    }
                    if (excludeSelf && targetRow >= sourceRow) {
                        targetRow++;
                    }
                    Object targetId = idValue(idGenerator.getId(targetTable, targetRow), targetDatatype);
                    rows.add(List.of(sourceId, targetId));
                }
            }
            exportBatch(tableName, batchNumber, List.of(sourceColumn, targetColumn), rows, exporters);
        }
    }

    private static long batchSeed(String tableName, int batchNumber) {
        return SEED ^ (tableName.hashCode() * 0x9E3779B97F4A7C15L) ^ (batchNumber * 0xBF58476D1CE4E5B9L);
    }

    private static void exportBatch(String tableName, int batchNumber, List<String> columns,
                                    List<List<Object>> rows, List<DataExporter> exporters) {
        GeneratedTable generatedTable = new GeneratedTable(
            UUID.randomUUID(), tableName + "_" + batchNumber, columns, rows
        );
        for (DataExporter exporter : exporters) {
            try {
                exporter.write(generatedTable);
            } catch (IOException e) {
                throw new UncheckedIOException(
                    "Failed to export table '" + tableName + "' as " + exporter.getFormat(), e);
            }
        }
    }

    private static Object generateValue(DataProvider dataProvider, ColumnDatatype datatype, String regexPattern,
                                        NumericDistribution distribution) {
        return switch (datatype) {
            case STRING -> regexPattern == null
                ? dataProvider.generateStringType()
                : dataProvider.generateStringType(regexPattern);
            case BOOLEAN -> dataProvider.generateBooleanType();
            case INTEGER, FLOAT, TIME -> dataProvider.generateNumeric(datatype, distribution);
            case DATE -> distribution == null
                ? dataProvider.generateDateType()
                : dataProvider.generateNumeric(datatype, distribution);
        };
    }
}
