package cz.cuni.mff.simekjan.generator;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Maps zero-based table row numbers to IDs in disjoint, zero-based ranges.
 * Instances with the same seed and table configuration produce the same IDs,
 * regardless of the order in which tables are provided.
 *
 * <p>Each table receives a contiguous range in sorted name order. Within that
 * range, an affine permutation maps row {@code r} to
 * {@code (multiplier * r + increment) mod count}. The multiplier is coprime
 * to the row count, so every row maps to a different position in the range.
 * The permutation is deterministic, not cryptographically secure or a
 * uniformly random shuffle.</p>
 */
public final class IdGenerator {

    public static final String HASH_VERSION = "fnv1a64-splitmix64-v1";
    public static final String PERMUTATION_VERSION = "affine-modulo-v1";

    private static final long FNV_OFFSET = 0xcbf29ce484222325L;
    private static final long FNV_PRIME = 0x100000001b3L;
    private final Map<String, TableRange> ranges;

    /**
     * Configures ranges in case-sensitive, natural table-name order
     * ({@link String#compareTo(String)}). The total row count cannot exceed Long.MAX_VALUE.
     *
     * @param seed   seed shared by all instances generating the same dataset
     * @param tables table names and row counts, in any order
     */
    public IdGenerator(long seed, List<Table> tables) {
        if (tables == null) {
            throw new IllegalArgumentException("Tables must not be null");
        }

        List<Table> sortedTables = new ArrayList<>(tables.size());
        for (Table table : tables) {
            if (table == null) {
                throw new IllegalArgumentException("Table must not be null");
            }
            sortedTables.add(table);
        }
        // Use the same range layout even if callers supply tables in different orders.
        sortedTables.sort(Comparator.comparing(Table::name));

        Map<String, TableRange> configuredRanges = new HashMap<>();
        // The running offset partitions [0, total row count) into disjoint ranges.
        long offset = 0;
        for (Table table : sortedTables) {
            if (table.rowCount() > Long.MAX_VALUE - offset) {
                throw new IllegalArgumentException("Total row count exceeds Long.MAX_VALUE");
            }
            long hash = hash(seed, table.name());
            long count = table.rowCount();
            // Coprimality makes multiplication invertible modulo count. Empty and
            // singleton tables need no permutation; a singleton always maps to zero.
            long multiplier = count > 1 ? coprimeMultiplier(hash, count) : 0;
            long increment = count > 1 ? Math.floorMod(mix(hash), count) : 0;
            TableRange range = new TableRange(offset, count, multiplier, increment);
            if (configuredRanges.putIfAbsent(table.name(), range) != null) {
                throw new IllegalArgumentException("Duplicate table name: " + table.name());
            }
            offset += count;
        }
        ranges = Map.copyOf(configuredRanges);
    }

    /**
     * Returns the ID for a zero-based row number, independently of call order.
     *
     * @throws IllegalArgumentException if the table or row number is invalid
     */
    public long getId(String tableName, long rowNumber) {
        TableRange range = tableName == null ? null : ranges.get(tableName);
        if (range == null) {
            throw new IllegalArgumentException("Unknown table: " + tableName);
        }
        if (rowNumber < 0 || rowNumber >= range.count()) {
            throw new IllegalArgumentException("Invalid row number " + rowNumber + " for table " + tableName);
        }
        // Evaluate the same affine permutation in both paths. Use modular
        // multiplication when the direct product and sum would overflow.
        long permuted;
        if (rowNumber == 0 || range.multiplier() <= (Long.MAX_VALUE - range.increment()) / rowNumber) {
            permuted = (range.multiplier() * rowNumber + range.increment()) % range.count();
        } else {
            permuted = multiplyAddMod(range.multiplier(), rowNumber, range.increment(), range.count());
        }
        // Add the table's offset to turn its local permutation into a global ID.
        return range.offset() + permuted;
    }

    /**
     * A table's exact name and non-negative number of rows.
     */
    public record Table(String name, long rowCount) {
        public Table {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Table name must not be blank");
            }
            if (rowCount < 0) {
                throw new IllegalArgumentException("Row count must not be negative: " + rowCount);
            }
        }
    }

    /** A half-open range [offset, offset + count) and its permutation parameters. */
    private record TableRange(long offset, long count, long multiplier, long increment) {
    }

    /**
     * Computes (multiplier * row + increment) mod modulus without overflowing.
     * All arguments are non-negative and the multiplier and increment are less
     * than the positive modulus. Binary multiplication accumulates contributions
     * from the set bits of the row, reducing after each addition and doubling.
     */
    private static long multiplyAddMod(long multiplier, long row, long increment, long modulus) {
        long result = increment;
        while (row != 0) {
            if ((row & 1) != 0) {
                result = addMod(result, multiplier, modulus);
            }
            row >>>= 1;
            if (row != 0) {
                multiplier = addMod(multiplier, multiplier, modulus);
            }
        }
        return result;
    }

    /**
     * Adds two values already in [0, modulus), modulo a positive modulus.
     * Subtraction is used when the sum crosses the modulus, avoiding overflow.
     */
    private static long addMod(long left, long right, long modulus) {
        return left >= modulus - right ? left - (modulus - right) : left + right;
    }

    /**
     * Hashes the UTF-8 table name with FNV-1a, combines it with the seed, then
     * applies the SplitMix64 finalizer. Byte order and arithmetic wraparound are
     * part of the versioned algorithm and must remain stable for reproducibility.
     */
    private static long hash(long seed, String name) {
        long hash = FNV_OFFSET;
        for (byte value : name.getBytes(StandardCharsets.UTF_8)) {
            hash = (hash ^ (value & 0xffL)) * FNV_PRIME;
        }
        return mix(hash ^ seed);
    }

    /**
     * Applies the SplitMix64 finalizer to mix bits deterministically. Java's
     * long multiplication intentionally wraps modulo 2^64.
     */
    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }

    /**
     * Chooses a multiplier in [1, count) for count > 1, starting from the hash
     * and advancing cyclically until it is coprime to count. This guarantees the
     * affine mapping is a bijection even when count is composite.
     */
    private static long coprimeMultiplier(long hash, long count) {
        long candidate = Math.floorMod(hash, count - 1) + 1;
        while (gcd(candidate, count) != 1) {
            candidate = candidate == count - 1 ? 1 : candidate + 1;
        }
        return candidate;
    }

    /** Computes the greatest common divisor using the Euclidean algorithm. */
    private static long gcd(long a, long b) {
        while (b != 0) {
            long remainder = a % b;
            a = b;
            b = remainder;
        }
        return a;
    }
}
