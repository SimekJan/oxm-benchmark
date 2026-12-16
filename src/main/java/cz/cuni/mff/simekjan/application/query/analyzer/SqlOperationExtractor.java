package cz.cuni.mff.simekjan.application.query.analyzer;

import cz.cuni.mff.simekjan.application.column.ColumnEntity;
import cz.cuni.mff.simekjan.application.dataset.DatasetEntity;
import cz.cuni.mff.simekjan.application.operation.OperationChildSlot;
import cz.cuni.mff.simekjan.application.operation.OperationEntity;
import cz.cuni.mff.simekjan.application.operation.OperationService;
import cz.cuni.mff.simekjan.application.query.QueryEntity;
import cz.cuni.mff.simekjan.application.relationship.RelationshipEntity;
import cz.cuni.mff.simekjan.application.table.TableEntity;
import cz.cuni.mff.simekjan.model.RelationshipType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.BooleanValue;
import net.sf.jsqlparser.expression.DateValue;
import net.sf.jsqlparser.expression.DoubleValue;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.Function;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.NotExpression;
import net.sf.jsqlparser.expression.SignedExpression;
import net.sf.jsqlparser.expression.StringValue;
import net.sf.jsqlparser.expression.TimeValue;
import net.sf.jsqlparser.expression.TimestampValue;
import net.sf.jsqlparser.expression.operators.conditional.AndExpression;
import net.sf.jsqlparser.expression.operators.conditional.OrExpression;
import net.sf.jsqlparser.expression.operators.relational.Between;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.expression.operators.relational.GreaterThan;
import net.sf.jsqlparser.expression.operators.relational.MinorThan;
import net.sf.jsqlparser.expression.operators.relational.ParenthesedExpressionList;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.FromItem;
import net.sf.jsqlparser.statement.select.Join;
import net.sf.jsqlparser.statement.select.OrderByElement;
import net.sf.jsqlparser.statement.select.ParenthesedSelect;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.SetOperationList;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.select.SelectItem;
import net.sf.jsqlparser.statement.select.WithItem;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Converts SQL query structure into query operation metadata.
 */
@Slf4j
@RequiredArgsConstructor
final class SqlOperationExtractor {

    private final OperationService operationService;

    /**
     * Parses SELECT statements and adds their extracted operations to the query.
     *
     * @param dataset     schema used to resolve SQL tables and columns
     * @param queryEntity query that will own the extracted operations
     * @param sql         SQL text containing one or more SELECT statements
     */
    void extract(DatasetEntity dataset, QueryEntity queryEntity, String sql) {
        if (dataset == null || queryEntity == null || sql == null || sql.isBlank()) {
            throw new IllegalArgumentException("Dataset, query entity, and SQL text are required for SQL analysis");
        }

        List<Statement> statements;
        try {
            statements = CCJSqlParserUtil.parseStatements(sql);
        } catch (JSQLParserException exception) {
            throw new IllegalArgumentException("Invalid SQL query", exception);
        }

        List<OperationEntity> operations = new ArrayList<>();
        Set<String> unsupportedFeatures = new LinkedHashSet<>();
        if (statements.isEmpty()) {
            throw new IllegalArgumentException("At least one SELECT statement is required");
        }
        if (statements.size() > 1) {
            unsupportedFeatures.add("multiple statements");
        }
        for (Statement statement : statements) {
            if (!(statement instanceof Select select)) {
                throw new IllegalArgumentException("Only SELECT statements can be analyzed");
            }
            extractSelect(select, dataset, queryEntity, Set.of(), operations, unsupportedFeatures);
        }

        combineAtRoot(queryEntity, operations);
        if (!unsupportedFeatures.isEmpty()) {
            log.warn(
                "SQL query '{}' has partially extracted operation metadata; unsupported features: {}",
                queryEntity.getName(),
                String.join(", ", unsupportedFeatures)
            );
        }
    }

    /**
     * Walks CTEs, set-operation branches, and parenthesized SELECTs until reaching
     * the table-backed SELECT clauses that can be mapped to existing operations.
     *
     * @param select              parsed SELECT statement
     * @param dataset             schema used to resolve SQL tables and columns
     * @param queryEntity         query that will own the extracted operations
     * @param inheritedCtes       CTE names visible from the enclosing SELECT
     * @param operations          operations collected from this SELECT
     * @param unsupportedFeatures features that could not be represented
     */
    private void extractSelect(
        Select select,
        DatasetEntity dataset,
        QueryEntity queryEntity,
        Set<String> inheritedCtes,
        List<OperationEntity> operations,
        Set<String> unsupportedFeatures
    ) {
        Set<String> cteNames = new HashSet<>(inheritedCtes);
        for (WithItem<?> withItem : nullToEmpty(select.getWithItemsList())) {
            if (withItem.getAliasName() != null) {
                cteNames.add(ColumnResolver.normalizeSqlIdentifier(withItem.getAliasName()));
                unsupportedFeatures.add(withItem.isRecursive()
                    ? "recursive CTE " + withItem.getAliasName()
                    : "CTE " + withItem.getAliasName());
            }
        }
        for (WithItem<?> withItem : nullToEmpty(select.getWithItemsList())) {
            if (withItem.getSelect() != null) {
                extractSelect(
                    withItem.getSelect(), dataset, queryEntity, cteNames, operations, unsupportedFeatures
                );
            }
        }

        if (select.getLimit() != null || select.getOffset() != null || select.getFetch() != null) {
            unsupportedFeatures.add("row limits or offsets");
        }
        if (select instanceof ParenthesedSelect parenthesedSelect) {
            extractSelect(
                parenthesedSelect.getSelect(), dataset, queryEntity, cteNames, operations, unsupportedFeatures
            );
            return;
        }
        if (select instanceof SetOperationList setOperationList) {
            if (setOperationList.getOperations() != null) {
                setOperationList.getOperations().forEach(
                    operation -> unsupportedFeatures.add("set operation " + operation)
                );
            }
            for (Select branch : setOperationList.getSelects()) {
                extractSelect(branch, dataset, queryEntity, cteNames, operations, unsupportedFeatures);
            }
            for (OrderByElement orderByElement : nullToEmpty(setOperationList.getOrderByElements())) {
                if (orderByElement.getExpression() instanceof Column) {
                    unsupportedFeatures.add("ORDER BY on set-operation result");
                } else {
                    unsupportedFeatures.add("non-column ORDER BY expression");
                }
            }
            return;
        }
        if (!(select instanceof PlainSelect plainSelect)) {
            throw new IllegalArgumentException("Only SELECT statements can be analyzed");
        }

        extractPlainSelect(plainSelect, dataset, queryEntity, cteNames, operations, unsupportedFeatures);
    }

    /**
     * Extracts representable operations from a table-backed SELECT.
     *
     * @param plainSelect         parsed SELECT clauses
     * @param dataset             schema used to resolve SQL tables and columns
     * @param queryEntity         query that will own the extracted operations
     * @param cteNames            CTE names visible from this SELECT
     * @param operations          operations collected from this SELECT
     * @param unsupportedFeatures features that could not be represented
     */
    private void extractPlainSelect(
        PlainSelect plainSelect,
        DatasetEntity dataset,
        QueryEntity queryEntity,
        Set<String> cteNames,
        List<OperationEntity> operations,
        Set<String> unsupportedFeatures
    ) {
        Table fromTable = requireTable(plainSelect.getFromItem(), "FROM");
        boolean fromCte = isCte(fromTable, cteNames);
        ColumnResolver columnResolver = new ColumnResolver(dataset);
        if (!fromCte) {
            columnResolver.register(fromTable);
        }

        List<Join> joins = nullToEmpty(plainSelect.getJoins());
        for (Join join : joins) {
            if (!(join.isInnerJoin() || join.isLeft()) || join.isOuter() || join.isStraight()
                || join.isSemi() || join.isApply() || join.isAsOf() || join.isRight() || join.isFull()
                || join.isCross() || join.isNatural() || join.isSimple()) {
                throw new IllegalArgumentException("Only inner and left equi-joins are supported");
            }
            Table joinedTable = requireTable(join.getFromItem(), "JOIN");
            if (!isCte(joinedTable, cteNames)) {
                columnResolver.register(joinedTable);
            }
        }

        // The operation model has no CTE or derived-table node. Still validate
        // physical JOIN tables above, but do not treat CTE aliases as dataset tables.
        if (fromCte) {
            unsupportedFeatures.add("SELECT from CTE result " + fromTable.getName());
            return;
        }

        for (Join join : joins) {
            if (isCte((Table) join.getFromItem(), cteNames)) {
                continue;
            }
            Collection<Expression> onExpressions = join.getOnExpressions();
            if (onExpressions == null || onExpressions.isEmpty()) {
                throw new IllegalArgumentException("JOIN requires an equality condition between columns");
            }
            for (Expression onExpression : onExpressions) {
                operations.addAll(extractJoinOperations(onExpression, queryEntity, columnResolver));
            }
        }

        for (SelectItem<?> selectItem : plainSelect.getSelectItems()) {
            Expression expression = selectItem.getExpression();
            if (expression instanceof Function function) {
                OperationEntity aggregate = extractAggregate(function, queryEntity, columnResolver);
                if (aggregate != null) {
                    operations.add(aggregate);
                } else {
                    unsupportedFeatures.add("SELECT function " + function.getName());
                }
            } else if (expression instanceof Column column) {
                columnResolver.resolve(column);
            } else if (expression instanceof net.sf.jsqlparser.statement.select.AllTableColumns allTableColumns) {
                columnResolver.resolveTable(allTableColumns.getTable().getName());
            } else if (!(expression instanceof net.sf.jsqlparser.statement.select.AllColumns)
                && !isLiteral(expression)) {
                unsupportedFeatures.add("SELECT expression " + expression.getClass().getSimpleName());
            }
        }

        if (plainSelect.getWhere() != null) {
            if (isRepresentablePredicate(plainSelect.getWhere())) {
                operations.add(extractPredicate(plainSelect.getWhere(), queryEntity, columnResolver));
            } else {
                unsupportedFeatures.add("WHERE predicate " + plainSelect.getWhere().getClass().getSimpleName());
            }
        }

        if (plainSelect.getDistinct() != null) {
            unsupportedFeatures.add("DISTINCT");
        }
        if (plainSelect.getHaving() != null) {
            unsupportedFeatures.add("HAVING");
        }
        if (plainSelect.getQualify() != null) {
            unsupportedFeatures.add("QUALIFY");
        }
        if (plainSelect.getGroupBy() != null) {
            unsupportedFeatures.add("GROUP BY");
        }

        if (plainSelect.getGroupBy() != null
            && plainSelect.getGroupBy().getGroupByExpressionList() != null) {
            for (Expression groupByExpression : plainSelect.getGroupBy().getGroupByExpressionList()) {
                if (groupByExpression instanceof Column column) {
                    columnResolver.resolve(column);
                } else {
                    unsupportedFeatures.add("non-column GROUP BY expression");
                }
            }
        }

        for (OrderByElement orderByElement : nullToEmpty(plainSelect.getOrderByElements())) {
            if (orderByElement.getExpression() instanceof Column column) {
                OperationEntity sort = createOperation(queryEntity, "SORT");
                sort.setColumn(columnResolver.resolve(column));
                operations.add(sort);
            } else {
                unsupportedFeatures.add("non-column ORDER BY expression");
            }
        }
    }

    /**
     * Checks whether a table reference names a visible CTE rather than a dataset table.
     *
     * @param table    parsed table reference
     * @param cteNames normalized CTE names in scope
     */
    private boolean isCte(Table table, Set<String> cteNames) {
        return cteNames.contains(ColumnResolver.normalizeSqlIdentifier(table.getName()));
    }

    /**
     * Converts an inner equi-join condition into JOIN operations.
     *
     * @param expression     parsed ON condition
     * @param queryEntity    query that will own the operations
     * @param columnResolver resolves both join columns against the dataset
     */
    private List<OperationEntity> extractJoinOperations(
        Expression expression,
        QueryEntity queryEntity,
        ColumnResolver columnResolver
    ) {
        if (expression instanceof ParenthesedExpressionList<?> expressionList && expressionList.size() == 1) {
            return extractJoinOperations(expressionList.getFirst(), queryEntity, columnResolver);
        }
        if (expression instanceof AndExpression andExpression) {
            List<OperationEntity> operations = new ArrayList<>();
            operations.addAll(extractJoinOperations(andExpression.getLeftExpression(), queryEntity, columnResolver));
            operations.addAll(extractJoinOperations(andExpression.getRightExpression(), queryEntity, columnResolver));
            return operations;
        }
        if (!(expression instanceof EqualsTo equalsTo)
            || !(equalsTo.getLeftExpression() instanceof Column left)
            || !(equalsTo.getRightExpression() instanceof Column right)) {
            throw new IllegalArgumentException("JOIN conditions must be equality comparisons between columns");
        }

        OperationEntity join = createOperation(queryEntity, "JOIN");
        join.setColumn1(columnResolver.resolve(left));
        join.setColumn2(columnResolver.resolve(right));
        return List.of(join);
    }

    /**
     * Converts an aggregate function to a supported operation when it has a schema-supported shape.
     *
     * @param function       parsed SQL function
     * @param queryEntity    query that will own the operation
     * @param columnResolver resolves the function's column against the dataset
     */
    private OperationEntity extractAggregate(
        Function function,
        QueryEntity queryEntity,
        ColumnResolver columnResolver
    ) {
        String functionName = function.getName().toUpperCase(Locale.ROOT);
        String operationType = switch (functionName) {
            case "COUNT" -> "COUNT";
            case "MIN", "MAX" -> "EXTREME";
            default -> null;
        };
        if (operationType == null || function.isDistinct()) {
            return null;
        }
        if (function.isAllColumns() || function.getParameters() == null
            || function.getParameters().size() != 1
            || !(function.getParameters().getFirst() instanceof Column column)) {
            return null;
        }
        ColumnEntity resolvedColumn = columnResolver.resolve(column);
        OperationEntity operation = createOperation(queryEntity, operationType);
        operation.setColumn(resolvedColumn);
        return operation;
    }

    /**
     * Checks whether a predicate can be represented without losing its boolean structure.
     *
     * @param expression parsed WHERE expression
     */
    private boolean isRepresentablePredicate(Expression expression) {
        if (expression instanceof ParenthesedExpressionList<?> expressionList && expressionList.size() == 1) {
            return isRepresentablePredicate(expressionList.getFirst());
        }
        if (expression instanceof AndExpression andExpression) {
            return isRepresentablePredicate(andExpression.getLeftExpression())
                && isRepresentablePredicate(andExpression.getRightExpression());
        }
        if (expression instanceof OrExpression orExpression) {
            return isRepresentablePredicate(orExpression.getLeftExpression())
                && isRepresentablePredicate(orExpression.getRightExpression());
        }
        if (expression instanceof NotExpression notExpression) {
            return isRepresentablePredicate(notExpression.getExpression());
        }
        if (expression instanceof Between between) {
            return !between.isNot()
                && between.getLeftExpression() instanceof Column
                && isLiteral(between.getBetweenExpressionStart())
                && isLiteral(between.getBetweenExpressionEnd());
        }
        if (expression instanceof EqualsTo || expression instanceof GreaterThan || expression instanceof MinorThan) {
            net.sf.jsqlparser.expression.BinaryExpression comparison = (net.sf.jsqlparser.expression.BinaryExpression) expression;
            return (comparison.getLeftExpression() instanceof Column
                && isLiteral(comparison.getRightExpression()))
                || (comparison.getRightExpression() instanceof Column
                && isLiteral(comparison.getLeftExpression()));
        }
        return false;
    }

    /**
     * Converts a WHERE expression into leaf operations and AND/OR/NOT parent nodes.
     *
     * @param expression     parsed WHERE expression or one of its nested expressions
     * @param queryEntity    query that will own the created operations
     * @param columnResolver resolves referenced columns against the dataset
     */
    private OperationEntity extractPredicate(
        Expression expression,
        QueryEntity queryEntity,
        ColumnResolver columnResolver
    ) {
        if (expression instanceof ParenthesedExpressionList<?> expressionList && expressionList.size() == 1) {
            return extractPredicate(expressionList.getFirst(), queryEntity, columnResolver);
        }
        if (expression instanceof AndExpression andExpression) {
            return createBinaryOperation(
                queryEntity,
                "AND",
                extractPredicate(andExpression.getLeftExpression(), queryEntity, columnResolver),
                extractPredicate(andExpression.getRightExpression(), queryEntity, columnResolver)
            );
        }
        if (expression instanceof OrExpression orExpression) {
            return createBinaryOperation(
                queryEntity,
                "OR",
                extractPredicate(orExpression.getLeftExpression(), queryEntity, columnResolver),
                extractPredicate(orExpression.getRightExpression(), queryEntity, columnResolver)
            );
        }
        if (expression instanceof NotExpression notExpression) {
            OperationEntity not = createOperation(queryEntity, "NOT");
            operationService.addChild(
                not,
                extractPredicate(notExpression.getExpression(), queryEntity, columnResolver),
                OperationChildSlot.OPERATION
            );
            return not;
        }
        if (expression instanceof EqualsTo equalsTo) {
            return extractComparison(equalsTo, "MATCH", queryEntity, columnResolver);
        }
        if (expression instanceof GreaterThan greaterThan) {
            return extractComparison(greaterThan, "MORE_THAN", queryEntity, columnResolver);
        }
        if (expression instanceof MinorThan minorThan) {
            return extractComparison(minorThan, "LESS_THAN", queryEntity, columnResolver);
        }
        if (expression instanceof Between between) {
            if (between.isNot() || !(between.getLeftExpression() instanceof Column column)) {
                throw new IllegalArgumentException("Only positive BETWEEN predicates on a column are supported");
            }
            OperationEntity range = createOperation(queryEntity, "RANGE");
            range.setColumn(columnResolver.resolve(column));
            range.setValue1(literalValue(between.getBetweenExpressionStart()));
            range.setValue2(literalValue(between.getBetweenExpressionEnd()));
            return range;
        }
        throw unsupported("WHERE predicate", expression);
    }

    /**
     * Creates a comparison operation, reversing directional comparisons when needed.
     *
     * @param comparison     parsed comparison expression
     * @param operationType  operation type when the column is on the left
     * @param queryEntity    query that will own the operation
     * @param columnResolver resolves the column against the dataset
     */
    private OperationEntity extractComparison(
        net.sf.jsqlparser.expression.BinaryExpression comparison,
        String operationType,
        QueryEntity queryEntity,
        ColumnResolver columnResolver
    ) {
        Expression left = comparison.getLeftExpression();
        Expression right = comparison.getRightExpression();
        if (left instanceof Column column) {
            OperationEntity operation = createOperation(queryEntity, operationType);
            operation.setColumn(columnResolver.resolve(column));
            operation.setValue(literalValue(right));
            return operation;
        }
        if (right instanceof Column column) {
            String reversedType = switch (operationType) {
                case "LESS_THAN" -> "MORE_THAN";
                case "MORE_THAN" -> "LESS_THAN";
                default -> operationType;
            };
            OperationEntity operation = createOperation(queryEntity, reversedType);
            operation.setColumn(columnResolver.resolve(column));
            operation.setValue(literalValue(left));
            return operation;
        }
        throw new IllegalArgumentException("Comparisons must have one column and one literal value");
    }

    /**
     * Converts a supported SQL literal to the string stored by an operation.
     *
     * @param expression parsed literal expression
     */
    private String literalValue(Expression expression) {
        if (expression instanceof StringValue stringValue) {
            return stringValue.getValue();
        }
        if (expression instanceof LongValue || expression instanceof DoubleValue
            || expression instanceof DateValue || expression instanceof TimeValue
            || expression instanceof TimestampValue || expression instanceof BooleanValue) {
            return expression.toString();
        }
        if (expression instanceof SignedExpression signedExpression) {
            return signedExpression.getSign() + literalValue(signedExpression.getExpression());
        }
        throw new IllegalArgumentException("Expected a literal value but found " + expression);
    }

    /**
     * Creates a binary parent operation and attaches its left and right children.
     *
     * @param queryEntity   query that owns the operation tree
     * @param operationType parent type, either AND or OR
     * @param first         left child
     * @param second        right child
     */
    private OperationEntity createBinaryOperation(
        QueryEntity queryEntity,
        String operationType,
        OperationEntity first,
        OperationEntity second
    ) {
        OperationEntity parent = createOperation(queryEntity, operationType);
        operationService.addChild(parent, first, OperationChildSlot.OPERATION1);
        operationService.addChild(parent, second, OperationChildSlot.OPERATION2);
        return parent;
    }

    /**
     * Creates an operation of the given type for the query.
     *
     * @param queryEntity   query that owns the operation
     * @param operationType operation type to create
     */
    private OperationEntity createOperation(QueryEntity queryEntity, String operationType) {
        return operationService.createOperation(queryEntity, operationType);
    }

    /**
     * Combines independent query operations under AND nodes.
     *
     * @param queryEntity query that owns the operations
     * @param operations  operations extracted from separate SELECT clauses
     */
    private void combineAtRoot(QueryEntity queryEntity, List<OperationEntity> operations) {
        if (operations.size() < 2) {
            return;
        }
        OperationEntity combined = operations.getFirst();
        for (int index = 1; index < operations.size(); index++) {
            combined = createBinaryOperation(queryEntity, "AND", combined, operations.get(index));
        }
    }

    /**
     * Requires a direct table reference in a FROM or JOIN clause.
     *
     * @param fromItem parsed table source
     * @param clause   clause name used in the error message
     */
    private Table requireTable(FromItem fromItem, String clause) {
        if (fromItem instanceof Table table) {
            return table;
        }
        throw new IllegalArgumentException(clause + " must reference a dataset table directly");
    }

    /**
     * Builds a consistent error for an unsupported expression.
     *
     * @param context    SQL clause containing the expression
     * @param expression expression that could not be mapped
     */
    private IllegalArgumentException unsupported(String context, Expression expression) {
        return new IllegalArgumentException(
            "Unsupported " + context + ": " + expression.getClass().getSimpleName()
        );
    }

    /**
     * Checks whether a SELECT item is a literal rather than a column or operation.
     *
     * @param expression SELECT item expression to check
     */
    private boolean isLiteral(Expression expression) {
        return expression instanceof StringValue || expression instanceof LongValue
            || expression instanceof DoubleValue || expression instanceof DateValue
            || expression instanceof TimeValue || expression instanceof TimestampValue
            || expression instanceof BooleanValue
            || expression instanceof SignedExpression signedExpression && isLiteral(signedExpression.getExpression());
    }

    /**
     * Replaces an optional parser list with an empty list.
     *
     * @param values parser-produced list that may be null
     */
    private <T> List<T> nullToEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }

    /**
     * Resolves SQL table and column references to entities in the dataset schema.
     */
    @RequiredArgsConstructor
    private static final class ColumnResolver {

        private final DatasetEntity dataset;
        private final Map<String, ResolvedTable> tablesByQualifier = new LinkedHashMap<>();

        /**
         * Adds a FROM/JOIN table and its SQL name or alias to the lookup map.
         *
         * @param sqlTable table reference from the parsed query
         */
        private void register(Table sqlTable) {
            List<TableEntity> matches = dataset.getTables().stream()
                .filter(candidate -> matchesIdentifier(candidate.getName(), sqlTable.getName()))
                .toList();
            if (matches.size() == 1) {
                TableEntity table = matches.getFirst();
                Map<String, ColumnEntity> columns = new LinkedHashMap<>();
                table.getColumns().forEach(column -> columns.put(column.getName(), column));
                registerQualifier(sqlTable, table.getName(), columns);
                return;
            }

            List<RelationshipEntity> relationships = dataset.getRelationships().stream()
                .filter(relationship -> relationship.getRelationshipType() == RelationshipType.MANY_TO_MANY)
                .filter(relationship -> matchesIdentifier(relationship.getName(), sqlTable.getName()))
                .toList();
            if (matches.isEmpty() && relationships.size() == 1) {
                RelationshipEntity relationship = relationships.getFirst();
                Map<String, ColumnEntity> columns = new LinkedHashMap<>();
                ColumnEntity sourceColumn = relationship.getSourceColumn();
                ColumnEntity targetColumn = relationship.getTargetColumn();
                columns.put(
                    sourceColumn.getTable().getName() + "_from_" + sourceColumn.getName(),
                    sourceColumn
                );
                columns.put(
                    targetColumn.getTable().getName() + "_to_" + targetColumn.getName(),
                    targetColumn
                );
                registerQualifier(sqlTable, relationship.getName(), columns);
                return;
            }
            if (matches.isEmpty() && relationships.isEmpty()) {
                throw new IllegalArgumentException("Unknown table in SQL query: " + sqlTable.getName());
            }
            throw new IllegalArgumentException("Ambiguous table in SQL query: " + sqlTable.getName());
        }

        private void registerQualifier(Table sqlTable, String tableName, Map<String, ColumnEntity> columns) {
            String qualifier = sqlTable.getAlias() == null
                ? sqlTable.getName()
                : sqlTable.getAlias().getName();
            String qualifierName = normalizeSqlIdentifier(qualifier);
            if (tablesByQualifier.containsKey(qualifierName)) {
                throw new IllegalArgumentException("Duplicate table alias in SQL query: " + qualifier);
            }
            tablesByQualifier.put(qualifierName, new ResolvedTable(tableName, columns));
        }

        /**
         * Finds a dataset column using a qualified or unqualified SQL column reference.
         *
         * @param sqlColumn parsed SQL column reference
         */
        private ColumnEntity resolve(Column sqlColumn) {
            String qualifier = sqlColumn.getTable() == null ? null : sqlColumn.getTable().getName();
            if (qualifier != null && !qualifier.isBlank()) {
                ResolvedTable table = resolveTable(qualifier);
                return findColumn(table, sqlColumn.getColumnName());
            }

            List<ColumnEntity> matches = tablesByQualifier.values().stream()
                .flatMap(table -> table.columns().entrySet().stream())
                .filter(entry -> matchesIdentifier(entry.getKey(), sqlColumn.getColumnName()))
                .map(Map.Entry::getValue)
                .toList();
            if (matches.size() != 1) {
                throw new IllegalArgumentException(
                    "Column " + sqlColumn.getColumnName()
                        + (matches.isEmpty() ? " does not exist in the query tables" : " is ambiguous")
                );
            }
            return matches.getFirst();
        }

        /**
         * Finds a table by its SQL name or alias.
         *
         * @param sqlQualifier table name or alias from the query
         */
        private ResolvedTable resolveTable(String sqlQualifier) {
            ResolvedTable table = tablesByQualifier.get(normalizeSqlIdentifier(sqlQualifier));
            if (table == null) {
                throw new IllegalArgumentException("Unknown table or alias: " + sqlQualifier);
            }
            return table;
        }

        /**
         * Finds a named column on one resolved table.
         *
         * @param table      dataset table to search
         * @param columnName SQL column identifier
         */
        private ColumnEntity findColumn(ResolvedTable table, String columnName) {
            List<ColumnEntity> matches = table.columns().entrySet().stream()
                .filter(entry -> matchesIdentifier(entry.getKey(), columnName))
                .map(Map.Entry::getValue)
                .toList();
            if (matches.size() != 1) {
                throw new IllegalArgumentException(
                    matches.isEmpty()
                        ? "Unknown column " + columnName + " in table " + table.name()
                        : "Ambiguous column " + columnName + " in table " + table.name()
                );
            }
            return matches.getFirst();
        }

        /**
         * Compares a schema identifier with an SQL identifier, respecting quoted names.
         *
         * @param schemaIdentifier identifier stored in the dataset
         * @param sqlIdentifier    identifier parsed from SQL
         */
        private static boolean matchesIdentifier(String schemaIdentifier, String sqlIdentifier) {
            return schemaIdentifier.equals(normalizeSqlIdentifier(sqlIdentifier));
        }

        /**
         * Unquotes SQL identifiers or lowercases unquoted identifiers.
         *
         * @param identifier SQL table, alias, or column identifier
         */
        private static String normalizeSqlIdentifier(String identifier) {
            if (isQuoted(identifier)) {
                return identifier.substring(1, identifier.length() - 1).replace("\"\"", "\"");
            }
            return identifier.toLowerCase(Locale.ROOT);
        }

        private record ResolvedTable(String name, Map<String, ColumnEntity> columns) {
        }

        /**
         * Checks whether an SQL identifier is double-quoted.
         *
         * @param identifier SQL identifier
         */
        private static boolean isQuoted(String identifier) {
            return identifier.length() >= 2 && identifier.startsWith("\"") && identifier.endsWith("\"");
        }
    }
}
