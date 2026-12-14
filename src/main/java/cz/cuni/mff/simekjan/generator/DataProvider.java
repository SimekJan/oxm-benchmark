package cz.cuni.mff.simekjan.generator;

import com.github.curiousoddman.rgxgen.RgxGen;
import cz.cuni.mff.simekjan.application.column.ColumnValueDistribution;
import cz.cuni.mff.simekjan.model.ColumnDatatype;

import java.time.LocalDate;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.regex.Pattern;

/**
 * Generates seeded values for the supported column datatypes.
 */
public class DataProvider {

    private final SplittableRandom random;

    public DataProvider(long seed) {
        random = new SplittableRandom(seed);
    }

    public String generateStringType() {
        return "value_" + random.nextInt(1_000_000);
    }

    /**
     * Generates a seeded string matching the entire Java regular expression.
     * Regex syntax is limited to the constructs supported by RgxGen.
     *
     * @throws IllegalArgumentException if the expression is invalid or cannot be generated correctly
     */
    public String generateStringType(String regex) {
        Pattern pattern = Pattern.compile(regex);
        RgxGen generator = RgxGen.parse(regex);
        String value = generator.generate(new Random(random.nextLong()));
        if (!pattern.matcher(value).matches()) {
            throw new IllegalArgumentException("Could not generate a matching string for regex: " + regex);
        }
        return value;
    }

    public boolean generateBooleanType() {
        return random.nextBoolean();
    }

    public int generateIntegerType() {
        return random.nextInt(1_000_000);
    }

    public float generateFloatType() {
        return random.nextFloat(0F, 1_000F);
    }

    Object generateNumeric(ColumnDatatype datatype, NumericDistribution distribution) {
        return distribution.generate(random, datatype);
    }

    Object generateDistributedValue(ColumnValueDistribution distribution) {
        return distribution.sample(random);
    }

    public LocalDate generateDateType() {
        return LocalDate.ofEpochDay(random.nextLong(0, 36_525));
    }
}
