package cz.cuni.mff.simekjan.application.column;

import cz.cuni.mff.simekjan.model.ColumnDatatype;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;

/**
 * Validated function-distribution bounds in the numeric form used for sampling.
 */
public record ColumnDistributionBounds(double min, double max) {

    public static ColumnDistributionBounds parse(ColumnDistribution distribution, ColumnDatatype type) {
        if (distribution.getDistribution() == null || distribution.getMin() == null || distribution.getMax() == null) {
            throw new ColumnConfigurationException("Function distribution requires a name and min and max");
        }

        double min;
        double max;
        try {
            if (type == ColumnDatatype.DATE) {
                min = LocalDate.parse(distribution.getMin()).toEpochDay();
                max = LocalDate.parse(distribution.getMax()).toEpochDay();
            } else if (type == ColumnDatatype.TIME) {
                min = LocalTime.parse(distribution.getMin()).toNanoOfDay();
                max = LocalTime.parse(distribution.getMax()).toNanoOfDay();
            } else if (type == ColumnDatatype.INTEGER || type == ColumnDatatype.FLOAT) {
                min = Double.parseDouble(distribution.getMin());
                max = Double.parseDouble(distribution.getMax());
            } else {
                throw new ColumnConfigurationException("Function distribution bounds are not supported for datatype " + type);
            }
        } catch (NumberFormatException | DateTimeParseException exception) {
            throw new ColumnConfigurationException("Invalid " + type + " function distribution bounds: "
                + distribution.getMin() + ", " + distribution.getMax());
        }

        if (!Double.isFinite(min) || !Double.isFinite(max) || min > max) {
            throw new ColumnConfigurationException("Function distribution requires finite ordered min and max");
        }
        if (type == ColumnDatatype.INTEGER
            && (min < Integer.MIN_VALUE || max > Integer.MAX_VALUE || min != Math.rint(min) || max != Math.rint(max))) {
            throw new ColumnConfigurationException("Integer distribution bounds must be integral and within the integer range");
        }
        if (type == ColumnDatatype.FLOAT) {
            if (min < -Float.MAX_VALUE || max > Float.MAX_VALUE) {
                throw new ColumnConfigurationException("Float distribution bounds must be within the finite float range");
            }
            float first = (float) min;
            float last = (float) max;
            first = first < min ? Math.nextUp(first) : first;
            last = last > max ? Math.nextDown(last) : last;
            if (first > last) {
                throw new ColumnConfigurationException("Float distribution bounds contain no representable float value");
            }
        }
        return new ColumnDistributionBounds(min, max);
    }
}
