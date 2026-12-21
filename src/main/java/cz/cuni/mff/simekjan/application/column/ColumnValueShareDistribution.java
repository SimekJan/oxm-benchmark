package cz.cuni.mff.simekjan.application.column;

import cz.cuni.mff.simekjan.model.ColumnDatatype;
import cz.cuni.mff.simekjan.model.ValueShareDistributionInner;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * An immutable, validated distribution of typed column values.
 */
public final class ColumnValueShareDistribution {
    private record Entry(Object value, long upperBound) {
    }

    private final List<Entry> entries;
    private final long total;

    private ColumnValueShareDistribution(List<Entry> entries, long total) {
        this.entries = List.copyOf(entries);
        this.total = total;
    }

    public static Map<String, Integer> toMap(List<ValueShareDistributionInner> values) {
        Map<String, Integer> result = new HashMap<>();
        for (ValueShareDistributionInner entry : values) {
            if (entry == null || entry.getValue() == null || entry.getCount() == null) {
                throw new ColumnConfigurationException("Each value share distribution entry requires a value and count");
            }
            if (result.putIfAbsent(entry.getValue(), entry.getCount()) != null) {
                throw new ColumnConfigurationException("Duplicate value in value share distribution: " + entry.getValue());
            }
        }
        return result;
    }

    public static void validate(ColumnEntity column) {
        Map<String, Integer> values = column.getValueShareDistribution();
        if (values == null || values.isEmpty()) {
            return;
        }

        Pattern pattern = null;
        if (column.getRegexPattern() != null && column.getDatatype() == ColumnDatatype.STRING) {
            try {
                pattern = Pattern.compile(column.getRegexPattern());
            } catch (PatternSyntaxException exception) {
                throw new ColumnConfigurationException("Invalid regex for column " + column.getName()
                    + ": " + exception.getDescription());
            }
        }
        long total = 0;
        for (var entry : values.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null || entry.getValue() < 0) {
                throw new ColumnConfigurationException("Value share distribution requires values and nonnegative counts for column "
                    + column.getName());
            }
            parse(entry.getKey(), column.getDatatype(), column.getName());
            if (pattern != null && !pattern.matcher(entry.getKey()).matches()) {
                throw new ColumnConfigurationException("Value does not match regex for column " + column.getName()
                    + ": " + entry.getKey());
            }
            try {
                total = Math.addExact(total, entry.getValue().longValue());
            } catch (ArithmeticException exception) {
                throw new ColumnConfigurationException("Value share distribution total is too large for column " + column.getName());
            }
        }
        if (total == 0) {
            throw new ColumnConfigurationException("Value share distribution requires a positive total count for column "
                + column.getName());
        }
    }

    public static ColumnValueShareDistribution from(ColumnEntity column) {
        validate(column);
        Map<String, Integer> values = column.getValueShareDistribution();
        if (values == null || values.isEmpty()) {
            return null;
        }

        List<Entry> entries = new ArrayList<>();
        long total = 0;
        for (var entry : values.entrySet().stream().sorted(Map.Entry.comparingByKey(Comparator.naturalOrder())).toList()) {
            total += entry.getValue();
            if (entry.getValue() > 0) {
                entries.add(new Entry(parse(entry.getKey(), column.getDatatype(), column.getName()), total));
            }
        }
        return new ColumnValueShareDistribution(entries, total);
    }

    public Object sample(SplittableRandom random) {
        long selected = random.nextLong(total);
        int low = 0;
        int high = entries.size() - 1;
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (selected < entries.get(middle).upperBound()) {
                high = middle;
            } else {
                low = middle + 1;
            }
        }
        return entries.get(low).value();
    }

    private static Object parse(String value, ColumnDatatype datatype, String columnName) {
        try {
            return switch (datatype) {
                case STRING -> value;
                case BOOLEAN -> {
                    if (!value.equals("true") && !value.equals("false")) {
                        throw new IllegalArgumentException("Expected true or false");
                    }
                    yield Boolean.valueOf(value);
                }
                case INTEGER -> Integer.valueOf(value);
                case FLOAT -> {
                    float number = Float.parseFloat(value);
                    if (!Float.isFinite(number)) {
                        throw new IllegalArgumentException("Expected a finite float");
                    }
                    yield number;
                }
                case DATE -> LocalDate.parse(value);
                case TIME -> LocalTime.parse(value);
            };
        } catch (IllegalArgumentException | DateTimeParseException exception) {
            throw new ColumnConfigurationException("Invalid " + datatype + " value for column " + columnName
                + ": " + value);
        }
    }
}
