package cz.cuni.mff.simekjan.runner.execution;

import queries.northwind.hibernate.queries.Query01_select_indexed;
import queries.northwind.hibernate.queries.Query07_join_indexed;
import queries.northwind.params.Q1_Params;
import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import cz.cuni.mff.simekjan.runner.config.RunnerConfig;
import cz.cuni.mff.simekjan.runner.registration.QueryRegistration;
import cz.cuni.mff.simekjan.runner.registration.RegistrationRegistry;
import cz.cuni.mff.simekjan.runner.registration.Submission;
import org.hibernate.Session;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BenchmarkTestsTest {
    private final BenchmarkTests benchmark = new BenchmarkTests();

    @TempDir
    Path directory;

    @Test
    void preparesTypedQueryAndParameters() throws IOException {
        Path paramsFile = Files.writeString(directory.resolve("params.yaml"), "Q1:\n  employeeId: 42\n");

        BenchmarkTests.PreparedQuery<Session, Q1_Params> prepared =
            benchmark.prepare(new Query01_select_indexed(), paramsFile);

        assertEquals("Q1", prepared.query().id());
        assertEquals(List.of(new Q1_Params(42L)), prepared.parameterSets());
    }

    @Test
    void preparesParameterlessQueryWithoutFile() {
        BenchmarkTests.PreparedQuery<Session, NoParams> prepared =
            benchmark.prepare(new Query07_join_indexed(), directory.resolve("missing.yaml"));

        assertEquals("Q7", prepared.query().id());
        assertEquals(List.of(new NoParams()), prepared.parameterSets());
    }

    @Test
    void runsOnlyConfiguredQueryIds() {
        RunnerConfig config = config(List.of("Q1"));

        var tests = benchmark.databaseTests(config, registry(List.of(
            new Query01_select_indexed(), new Query07_join_indexed())));

        assertEquals(1, tests.count());
    }

    @Test
    void rejectsConfiguredQueryIdsThatAreNotRegistered() {
        RunnerConfig config = config(List.of("Q404"));

        assertThrows(IllegalArgumentException.class,
            () -> benchmark.databaseTests(config, registry(List.of(new Query01_select_indexed()))));
    }

    private RunnerConfig config(List<String> queries) {
        return new RunnerConfig(1, 0, queries, directory.resolve("missing.yaml"), directory,
            Path.of("."), Path.of("."), Path.of("."), 1000, directory.resolve("out"),
            List.of(new RunnerConfig.Database("test-db", "test", "hibernate",
                Map.of("connection", "jdbc:unused"))));
    }

    private RegistrationRegistry registry(List<? extends HibernateQuery<?>> queries) {
        return new RegistrationRegistry(List.of(new QueryRegistration() {
            @Override
            public String backendId() {
                return "hibernate";
            }

            @Override
            public List<? extends HibernateQuery<?>> queries() {
                return queries;
            }
        }));
    }
}
