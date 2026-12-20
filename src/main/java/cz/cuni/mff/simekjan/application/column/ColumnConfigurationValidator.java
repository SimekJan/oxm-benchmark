package cz.cuni.mff.simekjan.application.column;

import cz.cuni.mff.simekjan.model.ColumnDatatype;
import cz.cuni.mff.simekjan.model.RelationshipInfo;
import cz.cuni.mff.simekjan.model.RelationshipType;

import java.util.UUID;

/**
 * Class for checking whether values distribution in a given column are defined correctly,
 * including its datatype, regex pattern, and function distribution.
 */
public final class ColumnConfigurationValidator {
    private ColumnConfigurationValidator() {
    }

    /**
     * Validates the configuration of a column, including its datatype, regex pattern, and function distribution.
     *
     * @param column     the column to validate
     * @param foreignKey whether the column is a foreign key
     */
    public static void validate(ColumnEntity column, boolean foreignKey) {
        validateRegexDatatype(column);
        ColumnValueShareDistribution.validate(column);
        validateFunctionDistribution(column, foreignKey);
    }

    private static void validateRegexDatatype(ColumnEntity column) {
        ColumnDatatype type = column.getDatatype();
        if (column.getRegexPattern() != null && type != ColumnDatatype.STRING) {
            throw new ColumnConfigurationException("Regex is not implemented for datatype " + type);
        }
    }

    private static void validateFunctionDistribution(ColumnEntity column, boolean foreignKey) {
        ColumnDatatype type = column.getDatatype();
        ColumnDistribution distribution = column.getFunctionDistribution();
        if (distribution == null) {
            return;
        }
        if (type == ColumnDatatype.BOOLEAN) {
            throw new ColumnConfigurationException("Function distribution is not implemented for datatype " + type);
        }
        if (column.isPartOfKey() || foreignKey) {
            throw new ColumnConfigurationException("Function distribution is not supported on key or foreign-key column "
                + column.getName());
        }
        if (type == ColumnDatatype.STRING) {
            if (distribution.getDistribution() == null || distribution.getMin() != null || distribution.getMax() != null) {
                throw new ColumnConfigurationException("String function distribution requires a name and does not support min or max");
            }
            return;
        }
        ColumnDistributionBounds.parse(distribution, type);
    }

    public static ColumnValueShareDistribution validateForGeneration(ColumnEntity column, boolean foreignKey) {
        boolean hasValues = column.getValueShareDistribution() != null && !column.getValueShareDistribution().isEmpty();
        if (hasValues && column.getFunctionDistribution() != null) {
            throw new ColumnConfigurationException("Value share distribution and function distribution cannot both be set for column "
                + column.getName());
        }
        if (hasValues && (column.isPartOfKey() || foreignKey)) {
            throw new ColumnConfigurationException("Value share distribution is not supported on key or foreign-key column "
                + column.getName());
        }
        validateRegexDatatype(column);
        ColumnValueShareDistribution valueShareDistribution = ColumnValueShareDistribution.from(column);
        validateFunctionDistribution(column, foreignKey);
        if (column.getDatatype() == ColumnDatatype.STRING && column.getFunctionDistribution() != null
            && column.getNumberOfUniqueValues() <= 0) {
            throw new ColumnConfigurationException("String function distribution requires a positive numberOfUniqueValues for column "
                + column.getName());
        }
        return valueShareDistribution;
    }

    /**
     * Checks if the given column is a foreign key in the specified relationship.
     *
     * @param relationship the relationship to check
     * @param columnId     the ID of the column to check
     * @return true if the column is a foreign key in the relationship, false otherwise
     */
    public static boolean isForeignKey(RelationshipInfo relationship, UUID columnId) {
        RelationshipType type = relationship.getRelationshipType();
        return ((type == RelationshipType.MANY_TO_ONE || type == RelationshipType.ONE_TO_ONE)
            && columnId.equals(relationship.getSourceColumnId()))
            || (type == RelationshipType.ONE_TO_MANY && columnId.equals(relationship.getTargetColumnId()));
    }

}
