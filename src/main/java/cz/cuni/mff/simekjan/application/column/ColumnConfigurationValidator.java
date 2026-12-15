package cz.cuni.mff.simekjan.application.column;

import cz.cuni.mff.simekjan.model.ColumnDatatype;
import cz.cuni.mff.simekjan.model.RelationshipInfo;
import cz.cuni.mff.simekjan.model.RelationshipType;

import java.time.LocalDate;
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
        ColumnValueDistribution.validate(column);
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
        Double min = distribution.getMin();
        Double max = distribution.getMax();
        if (type == ColumnDatatype.STRING) {
            if (distribution.getDistribution() == null || min != null || max != null) {
                throw new ColumnConfigurationException("String function distribution requires a name and does not support min or max");
            }
            return;
        }
        validateMinMax(min, max, type, distribution);
    }

    public static ColumnValueDistribution validateForGeneration(ColumnEntity column, boolean foreignKey) {
        boolean hasValues = column.getValueDistribution() != null && !column.getValueDistribution().isEmpty();
        if (hasValues && column.getFunctionDistribution() != null) {
            throw new ColumnConfigurationException("Value distribution and function distribution cannot both be set for column "
                + column.getName());
        }
        if (hasValues && (column.isPartOfKey() || foreignKey)) {
            throw new ColumnConfigurationException("Value distribution is not supported on key or foreign-key column "
                + column.getName());
        }
        validateRegexDatatype(column);
        ColumnValueDistribution valueDistribution = ColumnValueDistribution.from(column);
        validateFunctionDistribution(column, foreignKey);
        if (column.getDatatype() == ColumnDatatype.STRING && column.getFunctionDistribution() != null
            && column.getNumberOfUniqueValues() <= 0) {
            throw new ColumnConfigurationException("String function distribution requires a positive numberOfUniqueValues for column "
                + column.getName());
        }
        return valueDistribution;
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

    /**
     * Validates the minimum and maximum values for a numeric column's function distribution based on its datatype.
     *
     * @param min          the minimum value of the distribution
     * @param max          the maximum value of the distribution
     * @param type         the datatype of the column
     * @param distribution the column distribution to validate
     */
    private static void validateMinMax(Double min, Double max, ColumnDatatype type, ColumnDistribution distribution) {
        if (distribution.getDistribution() == null || min == null || max == null
            || !Double.isFinite(min) || !Double.isFinite(max) || min > max) {
            throw new ColumnConfigurationException("Function distribution requires a name and finite ordered min and max");
        }
        if (type == ColumnDatatype.INTEGER
            && (min < Integer.MIN_VALUE || max > Integer.MAX_VALUE || min != Math.rint(min) || max != Math.rint(max))) {
            throw new ColumnConfigurationException("Integer distribution bounds must be integral and within the integer range");
        }
        if (type == ColumnDatatype.DATE
            && (min < LocalDate.MIN.toEpochDay() || max > LocalDate.MAX.toEpochDay()
                || min != Math.rint(min) || max != Math.rint(max))) {
            throw new ColumnConfigurationException("Date distribution bounds must be integral epoch days within the supported date range");
        }
        if (type == ColumnDatatype.FLOAT) {
            if (min < -Float.MAX_VALUE || max > Float.MAX_VALUE) {
                throw new ColumnConfigurationException("Float distribution bounds must be within the finite float range");
            }
            float first = (float) (double) min;
            float last = (float) (double) max;
            first = first < min ? Math.nextUp(first) : first;
            last = last > max ? Math.nextDown(last) : last;
            if (first > last) {
                throw new ColumnConfigurationException("Float distribution bounds contain no representable float value");
            }
        }
    }
}
