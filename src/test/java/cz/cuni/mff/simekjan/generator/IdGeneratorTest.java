package cz.cuni.mff.simekjan.generator;

import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IdGeneratorTest {

    @Test
    void partitionsDenseIdSpaceAndPermutesEveryTable() {
        for (long seed : List.of(0L, 1L, -1L, Long.MIN_VALUE, Long.MAX_VALUE)) {
            List<IdGenerator.Table> tables = List.of(
                new IdGenerator.Table("empty", 0),
                new IdGenerator.Table("single", 1),
                new IdGenerator.Table("composite", 120),
                new IdGenerator.Table("prime", 127),
                new IdGenerator.Table("large", 10_000)
            );
            IdGenerator generator = new IdGenerator(seed, tables);
            Set<Long> allIds = new HashSet<>();
            long offset = 0;
            for (IdGenerator.Table table : tables.stream().sorted(Comparator.comparing(IdGenerator.Table::name)).toList()) {
                Set<Long> ids = new HashSet<>();
                for (long row = 0; row < table.rowCount(); row++) {
                    long id = generator.getId(table.name(), row);
                    assertTrue(id >= offset && id < offset + table.rowCount());
                    assertTrue(ids.add(id), "duplicate ID in " + table.name());
                    assertTrue(allIds.add(id), "duplicate ID across tables");
                }
                assertEquals(table.rowCount(), ids.size());
                offset += table.rowCount();
            }
            assertEquals(offset, allIds.size());
        }
    }

    @Test
    void reproducesIdsAcrossInstancesAndParallelCalls() {
        List<IdGenerator.Table> tables = new ArrayList<>(List.of(
            new IdGenerator.Table("other", 17), new IdGenerator.Table("TEST_TABLE", 10_000)));
        IdGenerator first = new IdGenerator(42, tables);
        IdGenerator second = new IdGenerator(42, tables);
        tables.clear();

        long[] sequential = LongStream.range(0, 10_000)
            .map(row -> first.getId("TEST_TABLE", row)).toArray();
        long[] parallel = LongStream.range(0, 10_000).parallel()
            .map(row -> second.getId("TEST_TABLE", row)).toArray();
        assertArrayEquals(sequential, parallel);
    }

    @Test
    void permutationsCoverManySmallRangeSizes() {
        for (int count = 1; count <= 200; count++) {
            IdGenerator generator = new IdGenerator(123, List.of(new IdGenerator.Table("table", count)));
            assertEquals(count, LongStream.range(0, count)
                .map(row -> generator.getId("table", row)).distinct().count());
        }
    }

    @Test
    void seedAndTableNameAffectPermutationButInputOrderDoesNot() {
        List<IdGenerator.Table> tables = List.of(
            new IdGenerator.Table("a", 101), new IdGenerator.Table("b", 101));
        IdGenerator first = new IdGenerator(42, tables);
        IdGenerator otherSeed = new IdGenerator(43, tables);
        IdGenerator reordered = new IdGenerator(42, List.of(tables.get(1), tables.get(0)));

        List<Long> ids = LongStream.range(0, 101).map(row -> first.getId("a", row)).boxed().toList();
        assertNotEquals(ids, LongStream.range(0, 101).map(row -> otherSeed.getId("a", row)).boxed().toList());
        assertNotEquals(ids, LongStream.range(0, 101).map(row -> first.getId("b", row) - 101).boxed().toList());
        for (int row = 0; row < 101; row++) {
            assertEquals(first.getId("a", row), reordered.getId("a", row));
            assertEquals(first.getId("b", row), reordered.getId("b", row));
        }
    }

    @Test
    void assignsRangesInCaseSensitiveUtf16NameOrderWithoutModifyingInput() {
        List<IdGenerator.Table> tables = new ArrayList<>(List.of(
            new IdGenerator.Table("z", 1),
            new IdGenerator.Table("\uD83D\uDE00", 1),
            new IdGenerator.Table("a", 1),
            new IdGenerator.Table("\uE000", 1),
            new IdGenerator.Table("A", 1),
            new IdGenerator.Table("empty", 0)));
        List<IdGenerator.Table> original = List.copyOf(tables);
        IdGenerator generator = new IdGenerator(1, tables);

        assertEquals(0, generator.getId("A", 0));
        assertEquals(1, generator.getId("a", 0));
        assertEquals(2, generator.getId("z", 0));
        assertEquals(3, generator.getId("\uD83D\uDE00", 0));
        assertEquals(4, generator.getId("\uE000", 0));
        assertEquals(original, tables);
    }

    @Test
    void supportsMaximumLongRowCount() {
        IdGenerator generator = new IdGenerator(9, List.of(
            new IdGenerator.Table("large", Long.MAX_VALUE),
            new IdGenerator.Table("empty", 0)));
        assertEquals(7323803108954808767L, generator.getId("large", 0));
        assertEquals(197563585329866751L, generator.getId("large", 1));
        assertEquals(6242450051491275944L, generator.getId("large", 2147483648L));
        assertEquals(5161096994027743121L, generator.getId("large", 4294967296L));
        assertEquals(1663550833912503968L, generator.getId("large", Long.MAX_VALUE / 2));
        assertEquals(5226670595724974976L, generator.getId("large", Long.MAX_VALUE - 1));
        assertThrows(IllegalArgumentException.class, () -> generator.getId("large", Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> new IdGenerator(9, List.of(
            new IdGenerator.Table("large", Long.MAX_VALUE),
            new IdGenerator.Table("tooLarge", 1))));
        IdGenerator last = new IdGenerator(9, List.of(
            new IdGenerator.Table("large", Long.MAX_VALUE - 1),
            new IdGenerator.Table("last", 1),
            new IdGenerator.Table("empty", 0)));
        assertEquals(Long.MAX_VALUE - 1, last.getId("last", 0));
    }

    @Test
    void longArithmeticMatchesArbitraryPrecisionForLargeRows() {
        Random random = new Random(123);
        for (long count : List.of(1L << 32, (1L << 32) + 1, 1L << 62, Long.MAX_VALUE - 1, Long.MAX_VALUE)) {
            for (long seed : List.of(0L, 9L, -1L, Long.MAX_VALUE)) {
                IdGenerator generator = new IdGenerator(seed, List.of(new IdGenerator.Table("large", count)));
                BigInteger modulus = BigInteger.valueOf(count);
                BigInteger increment = BigInteger.valueOf(generator.getId("large", 0));
                BigInteger multiplier = BigInteger.valueOf(generator.getId("large", 1))
                    .subtract(increment).mod(modulus);
                for (int i = 0; i < 100; i++) {
                    long row = Math.floorMod(random.nextLong(), count);
                    long expected = multiplier.multiply(BigInteger.valueOf(row)).add(increment)
                        .mod(modulus).longValueExact();
                    assertEquals(expected, generator.getId("large", row));
                }
            }
        }
    }

    @Test
    void assignsRangesBeyondIntegerMaxValue() {
        IdGenerator generator = new IdGenerator(7, List.of(
            new IdGenerator.Table("large", 1L << 32),
            new IdGenerator.Table("next", 2)));
        assertTrue(generator.getId("large", (1L << 32) - 1) < (1L << 32));
        Set<Long> nextIds = Set.of(generator.getId("next", 0), generator.getId("next", 1));
        assertEquals(Set.of(1L << 32, (1L << 32) + 1), nextIds);
    }

    @Test
    void rejectsInvalidConfigurationsAndLookups() {
        assertThrows(IllegalArgumentException.class, () -> new IdGenerator.Table(null, 1));
        assertThrows(IllegalArgumentException.class, () -> new IdGenerator.Table(" ", 1));
        assertThrows(IllegalArgumentException.class, () -> new IdGenerator.Table("a", -1));
        assertThrows(IllegalArgumentException.class, () -> new IdGenerator(0, null));
        List<IdGenerator.Table> withNull = new ArrayList<>();
        withNull.add(null);
        assertThrows(IllegalArgumentException.class, () -> new IdGenerator(0, withNull));
        assertThrows(IllegalArgumentException.class, () -> new IdGenerator(0, List.of(
            new IdGenerator.Table("a", 0), new IdGenerator.Table("a", 1))));

        IdGenerator generator = new IdGenerator(0, List.of(
            new IdGenerator.Table("a", 2), new IdGenerator.Table("empty", 0)));
        assertThrows(IllegalArgumentException.class, () -> generator.getId(null, 0));
        assertThrows(IllegalArgumentException.class, () -> generator.getId("unknown", 0));
        assertThrows(IllegalArgumentException.class, () -> generator.getId("a", -1));
        assertThrows(IllegalArgumentException.class, () -> generator.getId("a", 2));
        assertThrows(IllegalArgumentException.class, () -> generator.getId("empty", 0));
    }
}
