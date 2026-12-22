package cz.cuni.mff.simekjan.runner.config;

import dataset.northwind.hibernate.queries.basic.Query01_select_indexed;
import dataset.northwind.hibernate.queries.basic.Query02_select_non_indexed;
import dataset.northwind.hibernate.queries.basic.Query03_range_query_indexed;
import dataset.northwind.hibernate.queries.basic.Query04_range_query_non_indexed;
import dataset.northwind.params.Q1_Params;
import dataset.northwind.params.Q2_Params;
import dataset.northwind.params.Q3_Params;
import dataset.northwind.params.Q4_Params;
import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.api.Query;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParameterLoaderTest {

    private final ParameterLoader loader = new ParameterLoader();

    @TempDir
    Path directory;

    @Test
    void loadsExampleParameters() {
        Path file = Path.of("example-submission", "params.yaml");

        assertEquals(List.of(new Q1_Params(42L)),
            loader.loadAll(file, new Query01_select_indexed()));
        assertEquals(List.of(new Q2_Params("Steve"), new Q2_Params("John")),
            loader.loadAll(file, new Query02_select_non_indexed()));
        assertEquals(List.of(new Q3_Params(42L, 43L), new Q3_Params(50L, 51L), new Q3_Params(0L, 100L)),
            loader.loadAll(file, new Query03_range_query_indexed()));
        assertEquals(List.of(new Q4_Params(10.0F, 20.0F)),
            loader.loadAll(file, new Query04_range_query_non_indexed()));
    }

    @Test
    void parameterlessQueryDoesNotRequireFile() {
        assertEquals(List.of(new NoParams()), loader.loadAll(directory.resolve("missing.yaml"), query("Q7", NoParams.class)));
    }

    @Test
    void loadsDateAndCharacter() throws IOException {
        Path file = write("Q1:\n  date: 2026-10-01\n  letter: S\n");
        assertEquals(List.of(new DateParams(LocalDate.of(2026, 10, 1), 'S')),
            loader.loadAll(file, query("Q1", DateParams.class)));
    }

    @Test
    void rejectsMissingFileAndQuery() throws IOException {
        IllegalArgumentException missingFile = assertThrows(IllegalArgumentException.class,
            () -> loader.loadAll(directory.resolve("missing.yaml"), query("Q1", Q1_Params.class)));
        assertInstanceOf(IOException.class, missingFile.getCause());

        Path file = write("Q2:\n  firstName: Steve\n");
        IllegalArgumentException missingQuery = assertThrows(IllegalArgumentException.class,
            () -> loader.loadAll(file, query("Q1", Q1_Params.class)));
        assertTrue(missingQuery.getMessage().contains("Q1"));
    }

    @Test
    void rejectsInvalidMappings() throws IOException {
        for (String yaml : new String[]{
            "", "- Q1\n", "Q1: 42\n", "Q1:\n  employeeId: 42\nQ1:\n  employeeId: 43\n",
            "Q1:\n  employeeId: 42\n  employeeId: 43\n",
            "Q1:\n  employeeId: 42\n---\nQ1:\n  employeeId: 43\n",
            "Q1: [\n"
        }) {
            Path file = write(yaml);
            assertThrows(IllegalArgumentException.class, () -> loader.loadAll(file, query("Q1", Q1_Params.class)), yaml);
        }
    }

    @Test
    void rejectsMissingNullUnknownAndInvalidFields() throws IOException {
        for (String yaml : new String[]{
            "Q1: {}\n", "Q1:\n  employeeId: null\n", "Q1:\n  employeeId: 42\n  extra: 1\n",
            "Q1:\n  employeeId: wrong\n", "Q1:\n  employeeId: 42.5\n",
            "Q1:\n  employeeId: '42'\n", "Q1:\n  employeeId: 9223372036854775808\n"
        }) {
            Path file = write(yaml);
            assertThrows(IllegalArgumentException.class, () -> loader.loadAll(file, query("Q1", Q1_Params.class)), yaml);
        }
    }

    @Test
    void rejectsMalformedTupleParameters() throws IOException {
        for (String yaml : new String[]{
            "Q3:\n  (employeeIdFrom, employeeIdTo): []\n",
            "Q3:\n  (employeeIdFrom, employeeIdTo): [[42]]\n",
            "Q3:\n  (employeeIdFrom, employeeIdTo): [[42,]]\n",
            "Q3:\n  (employeeIdFrom, employeeIdTo): [42]\n"
        }) {
            Path file = write(yaml);
            assertThrows(IllegalArgumentException.class,
                () -> loader.loadAll(file, new Query03_range_query_indexed()), yaml);
        }
    }

    @Test
    void rejectsInvalidDateAndCharacter() throws IOException {
        for (String yaml : new String[]{
            "Q1:\n  date: invalid\n  letter: S\n", "Q1:\n  date: 2026-10-01\n  letter: Steve\n"
        }) {
            Path file = write(yaml);
            assertThrows(IllegalArgumentException.class, () -> loader.loadAll(file, query("Q1", DateParams.class)), yaml);
        }
    }

    private Path write(String content) throws IOException {
        return Files.writeString(directory.resolve("params.yaml"), content);
    }

    private static <P> Query<Object, P> query(String id, Class<P> type) {
        return new Query<>() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public Class<P> parameterType() {
                return type;
            }

            @Override
            public boolean isOrdered() {
                return false;
            }

            @Override
            public Object run(Object context, P params) {
                throw new UnsupportedOperationException();
            }
        };
    }

    record DateParams(LocalDate date, Character letter) {
    }
}
