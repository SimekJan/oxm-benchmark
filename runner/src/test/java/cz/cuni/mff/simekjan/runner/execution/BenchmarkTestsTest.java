package cz.cuni.mff.simekjan.runner.execution;

import queries.northwind.hibernate.queries.Query01_select_indexed;
import queries.northwind.hibernate.queries.Query07_join_indexed;
import queries.northwind.params.Q1_Params;
import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.api.Query;
import org.hibernate.Session;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
        assertEquals(new Q1_Params(42L), prepared.params());
    }

    @Test
    void preparesParameterlessQueryWithoutFile() {
        BenchmarkTests.PreparedQuery<Session, NoParams> prepared =
            benchmark.prepare(new Query07_join_indexed(), directory.resolve("missing.yaml"));

        assertEquals("Q7", prepared.query().id());
        assertEquals(new NoParams(), prepared.params());
    }

    @Test
    void runsWarmupOnceBeforeConfiguredMeasuredRuns() {
        var query = new InvocationCountingQuery();
        var params = new NoParams();

        benchmark.execute(new BenchmarkTests.PreparedQuery<>(query, params), "context", 3, true);

        assertEquals(4, query.invocations);
        assertEquals("context", query.lastContext);
        assertEquals(params, query.lastParams);
    }

    @Test
    void skipsWarmupAndRunsConfiguredMeasuredRuns() {
        var query = new InvocationCountingQuery();
        var params = new NoParams();

        benchmark.execute(new BenchmarkTests.PreparedQuery<>(query, params), "context", 3, false);

        assertEquals(3, query.invocations);
        assertEquals("context", query.lastContext);
        assertEquals(params, query.lastParams);
    }

    private static final class InvocationCountingQuery implements Query<String, NoParams> {
        private int invocations;
        private String lastContext;
        private NoParams lastParams;

        @Override
        public String id() {
            return "counting";
        }

        @Override
        public Class<NoParams> parameterType() {
            return NoParams.class;
        }

        @Override
        public Class<String> contextType() {
            return String.class;
        }

        @Override
        public boolean isOrdered() {
            return false;
        }

        @Override
        public Object run(String context, NoParams params) {
            invocations++;
            lastContext = context;
            lastParams = params;
            return null;
        }
    }
}
