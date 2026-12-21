package cz.cuni.mff.simekjan.generator;

import cz.cuni.mff.simekjan.application.column.ColumnDistribution;
import cz.cuni.mff.simekjan.application.column.ColumnDiscreteDistribution;
import cz.cuni.mff.simekjan.application.column.ColumnDistributionBounds;
import cz.cuni.mff.simekjan.model.ColumnDatatype;
import cz.cuni.mff.simekjan.model.ColumnFunctionDistribution.StartEnum;
import cz.cuni.mff.simekjan.model.FunctionDistribution;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.SplittableRandom;

/**
 * Represents a function distribution over numeric values, epoch days, nanoseconds of day, or discrete indices.
 *
 * @param distribution the function distribution to use for generating values
 * @param min          the minimum value of the distribution
 * @param max          the maximum value of the distribution
 * @param start        the starting point of the distribution
 * @param exponentialRate the exponential distribution rate
 * @param logarithmicBase the logarithmic distribution base
 * @param normalMean the normal distribution mean
 * @param normalDeviation the normal distribution deviation
 */
record NumericDistribution(FunctionDistribution distribution, double min, double max, StartEnum start,
                          double exponentialRate, double logarithmicBase, double normalMean,
                          double normalDeviation) {

    private static final double DEFAULT_EXPONENTIAL_RATE = 5.0;
    private static final double DEFAULT_LOGARITHMIC_BASE = 10.0;
    private static final double DEFAULT_NORMAL_MEAN = 0.5;
    private static final double DEFAULT_NORMAL_DEVIATION = 1.0 / 6.0;

    private static final NumericDistribution DEFAULT_INTEGER =
        new NumericDistribution(FunctionDistribution.UNIFORM, 0, 999_999, StartEnum.MIN,
            DEFAULT_EXPONENTIAL_RATE, DEFAULT_LOGARITHMIC_BASE, DEFAULT_NORMAL_MEAN,
            DEFAULT_NORMAL_DEVIATION);
    private static final NumericDistribution DEFAULT_FLOAT =
        new NumericDistribution(FunctionDistribution.UNIFORM, 0, Math.nextDown(1_000F), StartEnum.MIN,
            DEFAULT_EXPONENTIAL_RATE, DEFAULT_LOGARITHMIC_BASE, DEFAULT_NORMAL_MEAN,
            DEFAULT_NORMAL_DEVIATION);
    private static final NumericDistribution DEFAULT_TIME =
        new NumericDistribution(FunctionDistribution.UNIFORM, 0, LocalTime.MAX.toNanoOfDay(), StartEnum.MIN,
            DEFAULT_EXPONENTIAL_RATE, DEFAULT_LOGARITHMIC_BASE, DEFAULT_NORMAL_MEAN,
            DEFAULT_NORMAL_DEVIATION);

    static NumericDistribution from(ColumnDistribution value, ColumnDatatype datatype) {
        if (value == null) {
            return null;
        }
        ColumnDistributionBounds bounds = ColumnDistributionBounds.parse(value, datatype);
        return new NumericDistribution(value.getDistribution(), bounds.min(), bounds.max(), value.getStart(),
            value.getExponentialRate() == null ? DEFAULT_EXPONENTIAL_RATE : value.getExponentialRate(),
            value.getLogarithmicBase() == null ? DEFAULT_LOGARITHMIC_BASE : value.getLogarithmicBase(),
            value.getNormalMean() == null ? DEFAULT_NORMAL_MEAN : value.getNormalMean(),
            value.getNormalDeviation() == null ? DEFAULT_NORMAL_DEVIATION : value.getNormalDeviation());
    }

    static NumericDistribution forIndices(ColumnDiscreteDistribution value, int count) {
        StartEnum start = value.getStart() == null ? null : StartEnum.valueOf(value.getStart().name());
        return new NumericDistribution(value.getDistribution(), 0, count - 1, start,
            value.getExponentialRate() == null ? DEFAULT_EXPONENTIAL_RATE : value.getExponentialRate(),
            value.getLogarithmicBase() == null ? DEFAULT_LOGARITHMIC_BASE : value.getLogarithmicBase(),
            value.getNormalMean() == null ? DEFAULT_NORMAL_MEAN : value.getNormalMean(),
            value.getNormalDeviation() == null ? DEFAULT_NORMAL_DEVIATION : value.getNormalDeviation());
    }

    static NumericDistribution defaultFor(ColumnDatatype datatype) {
        return switch (datatype) {
            case INTEGER -> DEFAULT_INTEGER;
            case FLOAT -> DEFAULT_FLOAT;
            case TIME -> DEFAULT_TIME;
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
        if (datatype == ColumnDatatype.INTEGER || datatype == ColumnDatatype.DATE || datatype == ColumnDatatype.TIME) {
            long first = (long) min;
            long count = (long) max - first + 1;
            long result = first + sampleOffset(random, count);
            return switch (datatype) {
                case DATE -> LocalDate.ofEpochDay(result);
                case TIME -> LocalTime.ofNanoOfDay(result);
                default -> (int) result;
            };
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
            case EXPONENTIAL -> -Math.log1p(-random.nextDouble() * -Math.expm1(-exponentialRate)) / exponentialRate;
            case LOGARITHMIC -> logarithmicBase == 1.0
                ? random.nextDouble()
                : Math.expm1(random.nextDouble() * Math.log(logarithmicBase)) / (logarithmicBase - 1.0);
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
    private double normal(SplittableRandom random) {
        double value;
        do {
            double radius = Math.sqrt(-2.0 * Math.log(1.0 - random.nextDouble()));
            value = normalMean + radius * normalDeviation * Math.cos(2.0 * Math.PI * random.nextDouble());
        } while (value < 0.0 || value > 1.0);
        return value;
    }
}
