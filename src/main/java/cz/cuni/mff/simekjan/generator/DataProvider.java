package cz.cuni.mff.simekjan.generator;

import com.github.curiousoddman.rgxgen.RgxGen;
import cz.cuni.mff.simekjan.application.column.ColumnValueShareDistribution;
import cz.cuni.mff.simekjan.model.ColumnDatatype;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.regex.Pattern;

/**
 * Generates seeded values for the supported column datatypes.
 */
public class DataProvider {

    private static final int DEFAULT_STRING_COUNT = 1_000_000;
    private static final int MAX_CONSECUTIVE_DUPLICATES = 10_000;

    private final SplittableRandom random;

    public DataProvider(long seed) {
        random = new SplittableRandom(seed);
    }

    public String generateStringType() {
        return "value_" + random.nextInt(DEFAULT_STRING_COUNT);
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

    Object generateNumeric(ColumnDatatype datatype, NumericDistribution distribution) {
        NumericDistribution effective = distribution == null ? NumericDistribution.defaultFor(datatype) : distribution;
        return effective.generate(random, datatype);
    }

    Object generateValueShare(ColumnValueShareDistribution distribution) {
        return distribution.sample(random);
    }

    Object generateDistributedString(List<String> values, NumericDistribution distribution) {
        return values.get((int) distribution.sampleOffset(random, values.size()));
    }

    List<String> generateDistinctStrings(String columnName, String regex, int count) {
        List<String> values = new ArrayList<>();
        if (regex == null) {
            if (count > DEFAULT_STRING_COUNT) {
                throw new IllegalArgumentException("Cannot generate " + count + " distinct default strings for column "
                    + columnName + "; the default generator has " + DEFAULT_STRING_COUNT + " possible values");
            }
            Set<Integer> selected = new HashSet<>();
            for (int j = DEFAULT_STRING_COUNT - count; j < DEFAULT_STRING_COUNT; j++) {
                int candidate = random.nextInt(j + 1);
                if (!selected.add(candidate)) {
                    candidate = j;
                    selected.add(candidate);
                }
                values.add("value_" + candidate);
            }
        } else {
            Pattern pattern = Pattern.compile(regex);
            RgxGen generator = RgxGen.parse(regex);
            Set<String> selected = new HashSet<>();
            int duplicates = 0;
            while (values.size() < count) {
                String value = generator.generate(new Random(random.nextLong()));
                if (!pattern.matcher(value).matches()) {
                    throw new IllegalArgumentException("Could not generate a matching string for regex: " + regex);
                }
                if (selected.add(value)) {
                    values.add(value);
                    duplicates = 0;
                } else if (++duplicates >= MAX_CONSECUTIVE_DUPLICATES) {
                    throw new IllegalArgumentException("Could not generate " + count + " distinct strings for column "
                        + columnName + " after " + MAX_CONSECUTIVE_DUPLICATES + " consecutive duplicates");
                }
            }
        }
        for (int i = values.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            String value = values.get(i);
            values.set(i, values.get(j));
            values.set(j, value);
        }
        return List.copyOf(values);
    }

    public LocalDate generateDateType() {
        return LocalDate.ofEpochDay(random.nextLong(0, 36_525));
    }
}
