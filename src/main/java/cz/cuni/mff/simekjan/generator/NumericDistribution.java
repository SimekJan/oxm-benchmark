package cz.cuni.mff.simekjan.generator;

import cz.cuni.mff.simekjan.application.column.ColumnDistribution;
import cz.cuni.mff.simekjan.application.column.ColumnDiscreteDistribution;
import cz.cuni.mff.simekjan.application.column.ColumnDistributionBounds;
import cz.cuni.mff.simekjan.model.ColumnDatatype;
import cz.cuni.mff.simekjan.model.ColumnFunctionDistribution.StartEnum;
import cz.cuni.mff.simekjan.model.FunctionDistribution;

import java.time.LocalDate;
import java.util.SplittableRandom;

/**
 * Represents a function distribution over numeric values, epoch days, or discrete indices.
 *
 * @param distribution the function distribution to use for generating values
 * @param min          the minimum value of the distribution
 * @param max          the maximum value of the distribution
 * @param start        the starting point of the distribution
 */
record NumericDistribution(FunctionDistribution distribution, double min, double max, StartEnum start) {

    private static final NumericDistribution DEFAULT_INTEGER =
        new NumericDistribution(FunctionDistribution.UNIFORM, 0, 999_999, StartEnum.MIN);
    private static final NumericDistribution DEFAULT_FLOAT =
        new NumericDistribution(FunctionDistribution.UNIFORM, 0, Math.nextDown(1_000F), StartEnum.MIN);

    static NumericDistribution from(ColumnDistribution value, ColumnDatatype datatype) {
        if (value == null) {
            return null;
        }
        ColumnDistributionBounds bounds = ColumnDistributionBounds.parse(value, datatype);
        return new NumericDistribution(value.getDistribution(), bounds.min(), bounds.max(), value.getStart());
    }

    static NumericDistribution forIndices(ColumnDiscreteDistribution value, int count) {
        StartEnum start = value.getStart() == null ? null : StartEnum.valueOf(value.getStart().name());
        return new NumericDistribution(value.getDistribution(), 0, count - 1, start);
    }

    static NumericDistribution defaultFor(ColumnDatatype datatype) {
        return switch (datatype) {
            case INTEGER -> DEFAULT_INTEGER;
            case FLOAT -> DEFAULT_FLOAT;
            default -> throw new IllegalArgumentException("Unsupported numeric datatype: " + datatype);
        };
    }

    /**
     * Generates a random value based on the numeric distribution and the specified column datatype.
     *
     * @param random   the random number generator to use
     * @param datatype the datatype of the column
     * @return a randomly generated value based on the distribution and datatype
     */
    Object generate(SplittableRandom random, ColumnDatatype datatype) {
        if (datatype == ColumnDatatype.INTEGER || datatype == ColumnDatatype.DATE) {
            long first = (long) min;
            long count = (long) max - first + 1;
            long result = first + sampleOffset(random, count);
            return datatype == ColumnDatatype.DATE ? LocalDate.ofEpochDay(result) : (int) result;
        }

        if (datatype != ColumnDatatype.FLOAT) {
            throw new IllegalArgumentException("Unsupported numeric datatype: " + datatype);
        }
        float first = (float) min;
        float last = (float) max;
        first = first < min ? Math.nextUp(first) : first;
        last = last > max ? Math.nextDown(last) : last;
        if (first == last) {
            return first;
        }
        float result = (float) (min + sample(random) * (max - min));
        return Math.clamp(result, first, last);
    }

    long sampleOffset(SplittableRandom random, long count) {
        return distribution == FunctionDistribution.UNIFORM || distribution == FunctionDistribution.GENERAL
            ? random.nextLong(count)
            : Math.min(count - 1, (long) (sample(random) * count));
    }

    /**
     * Samples a value from the specified function distribution using the provided random number generator.
     *
     * @param random the random number generator to use for sampling
     * @return a sampled value from the distribution, normalized to the range [0, 1]
     */
    private double sample(SplittableRandom random) {
        double value = switch (distribution) {
            case GENERAL, UNIFORM -> random.nextDouble();
            case EXPONENTIAL -> -Math.log1p(-random.nextDouble() * -Math.expm1(-5.0)) / 5.0;
            case LOGARITHMIC -> Math.expm1(random.nextDouble() * Math.log(10.0)) / 9.0;
            case NORMAL -> normal(random);
        };
        if (start == StartEnum.MAX
            && (distribution == FunctionDistribution.EXPONENTIAL || distribution == FunctionDistribution.LOGARITHMIC)) {
            return 1.0 - value;
        }
        return value;
    }

    /**
     * Generates a normally distributed random value using the Box-Muller transform and normalizes it to the range [0, 1].
     *
     * @param random the random number generator to use for sampling
     * @return a normally distributed random value normalized to the range [0, 1]
     */
    private static double normal(SplittableRandom random) {
        double value;
        do {
            double radius = Math.sqrt(-2.0 * Math.log(1.0 - random.nextDouble()));
            value = 0.5 + radius * Math.cos(2.0 * Math.PI * random.nextDouble()) / 6.0;
        } while (value < 0.0 || value > 1.0);
        return value;
    }
}
