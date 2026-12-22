package cz.cuni.mff.simekjan.runner.execution;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import cz.cuni.mff.simekjan.runner.api.Query;
import cz.cuni.mff.simekjan.runner.backend.BackendRegistry;
import cz.cuni.mff.simekjan.runner.config.ParameterLoader;
import cz.cuni.mff.simekjan.runner.config.RunnerConfig;
import cz.cuni.mff.simekjan.runner.config.RunnerConfigLoader;
import cz.cuni.mff.simekjan.runner.registration.RegistrationRegistry;
import cz.cuni.mff.simekjan.runner.spi.ContextFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Creates JUnit benchmark cases for the registered queries.
 */
@ExtendWith(BenchmarkParameters.class)
@Execution(ExecutionMode.SAME_THREAD)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public final class BenchmarkTests {

    private RegistrationRegistry registry;
    private final BackendRegistry backends = new BackendRegistry();
    private final Map<String, ContextFactory> contextFactories = new LinkedHashMap<>();
    private final List<Measurement> measurements = new ArrayList<>();
    private Path outputDir;

    /**
     * Creates benchmark cases for each registered query parameter set.
     *
     * @param configFile configuration path supplied by the runner
     * @return benchmark cases
     */
    @TestFactory
    public Stream<DynamicTest> queries(Path configFile) {
        RunnerConfig config = new RunnerConfigLoader().load(configFile);
        outputDir = config.outputDir();
        registry = new RegistrationRegistry(config.sourceDir(), config.hibernateQueryDir(), config.mongoQueryDir(),
            config.neo4jQueryDir());
        return databaseTests(config, registry);
    }

    /**
     * Closes backend resources and writes completed timings, preserving all cleanup and output failures.
     */
    @AfterAll
    void closeRegistry() throws Exception {
        Exception failure = null;
        for (ContextFactory factory : contextFactories.values()) {
            try {
                factory.close();
            } catch (Exception e) {
                if (failure == null) {
                    failure = e;
                } else {
                    failure.addSuppressed(e);
                }
            }
        }
        try {
            if (registry != null) {
                registry.close();
            }
        } catch (Exception e) {
            if (failure == null) {
                failure = e;
            } else {
                failure.addSuppressed(e);
            }
        }
        try {
            if (outputDir != null) {
                Files.createDirectories(outputDir);
                new ObjectMapper().registerModule(new JavaTimeModule()).writerWithDefaultPrettyPrinter()
                    .writeValue(outputDir.resolve("timings.json").toFile(), new TimingReport(measurements));
            }
        } catch (Exception e) {
            if (failure == null) {
                failure = e;
            } else {
                failure.addSuppressed(e);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    /**
     * Creates database-scoped tests, including explicit failures for invalid registrations.
     */
    Stream<DynamicTest> databaseTests(RunnerConfig config, RegistrationRegistry registry) {
        outputDir = config.outputDir();
        if (config.databases().isEmpty()) {
            throw new IllegalArgumentException("No runner database entries configured");
        }
        var ids = new HashSet<String>();
        Set<String> selectedQueryIds = Set.copyOf(config.queries());
        var foundQueryIds = new HashSet<String>();
        List<DynamicTest> tests = config.databases().stream().flatMap(database -> {
            if (!ids.add(database.id())) {
                throw new IllegalArgumentException("Duplicate runner database entry: " + database.id());
            }
            var registration = registry.get(database.backend());
            var registeredQueries = registration.queries();
            var selectedQueries = registeredQueries.stream()
                .filter(query -> selectedQueryIds.isEmpty() || selectedQueryIds.contains(query.id()))
                .toList();
            selectedQueries.forEach(query -> foundQueryIds.add(query.id()));
            var failures = registration.failures();
            if (registeredQueries.isEmpty() && failures.isEmpty()) {
                System.out.println("No queries registered for " + database.id() + "; skipping database");
            }
            Stream<DynamicTest> failedTests = failures.stream().map(failure -> DynamicTest.dynamicTest(
                database.id() + " / " + failure.className(),
                () -> {
                    throw new AssertionError("Cannot load or instantiate " + failure.className(), failure.cause());
                }));
            selectedQueries.forEach(query ->
                System.out.println("Loaded query for " + database.id() + ": " + query.getClass().getName()));
            return Stream.concat(queryTests(config, database, selectedQueries, registration.mappedClasses()), failedTests);
        }).toList();
        if (!selectedQueryIds.isEmpty()) {
            var missingQueryIds = new HashSet<>(selectedQueryIds);
            missingQueryIds.removeAll(foundQueryIds);
            if (!missingQueryIds.isEmpty()) {
                throw new IllegalArgumentException("Selected queries not found: " + missingQueryIds);
            }
        }
        return tests.stream();
    }

    /**
     * Creates one dynamic test per parameter set and records its durations under one query measurement.
     */
    Stream<DynamicTest> queryTests(RunnerConfig config, RunnerConfig.Database database,
                                   List<? extends Query<?, ?>> queries, List<Class<?>> mappedClasses) {
        return queries.stream().flatMap(query -> queryTest(config, database, query, mappedClasses));
    }

    /**
     * Prepares a query once, then creates independently executable tests for its parameter sets.
     * Parameter-loading failures are represented as a query-level test failure.
     */
    <C, P> Stream<DynamicTest> queryTest(RunnerConfig config, RunnerConfig.Database database,
                                         Query<C, P> query, List<Class<?>> mappedClasses) {
        String queryName = database.id() + " / " + query.getClass().getName();
        PreparedQuery<C, P> prepared;
        try {
            prepared = prepare(query, config.paramsFile());
        } catch (Throwable failure) {
            return Stream.of(DynamicTest.dynamicTest(queryName, () -> {
                throw new AssertionError("Query failed: " + query.getClass().getName(), failure);
            }));
        }

        Measurement measurement = new Measurement(database.id(), database.database(), database.backend(),
            query.id(), query.getClass().getName(), new ArrayList<>());
        measurements.add(measurement);
        return java.util.stream.IntStream.range(0, prepared.parameterSets().size())
            .mapToObj(index -> {
                P params = prepared.parameterSets().get(index);
                List<Long> durationsNanos = new ArrayList<>();
                measurement.parameterSets().add(new ParameterSetMeasurement(params, durationsNanos));
                return DynamicTest.dynamicTest(queryName + " / parameter set " + (index + 1), () -> {
                    try {
                        ContextFactory factory = contextFactories.computeIfAbsent(database.id(),
                            id -> backends.get(database.backend())
                                .createContextFactory(database.connection(), mappedClasses));
                        try (var context = factory.open()) {
                            execute(prepared, index, context.value(), config.numberOfRuns(),
                                config.warmupRuns(), durationsNanos);
                        }
                    } catch (Throwable failure) {
                        throw new AssertionError("Query failed: " + query.getClass().getName()
                            + " with parameter set " + (index + 1), failure);
                    }
                });
            });
    }

    /**
     * Runs the selected parameter set's warmups, then measures each repetition around {@code run} only.
     */
    <C, P> void execute(PreparedQuery<C, P> prepared, int parameterSetIndex, Object context,
                        int numberOfRuns, int warmupRuns, List<Long> durationsNanos) {
        C typedContext = prepared.query().contextType().cast(context);
        P params = prepared.parameterSets().get(parameterSetIndex);
        for (int warmup = 0; warmup < warmupRuns; warmup++) {
            prepared.query().run(typedContext, params);
        }
        for (int run = 0; run < numberOfRuns; run++) {
            long start = System.nanoTime();
            prepared.query().run(typedContext, params);
            durationsNanos.add(System.nanoTime() - start);
        }
    }

    /**
     * Loads and type-binds all configured parameter sets for a query.
     */
    <C, P> PreparedQuery<C, P> prepare(Query<C, P> query, Path paramsFile) {
        List<P> parameterSets = new ParameterLoader().loadAll(paramsFile, query);
        return new PreparedQuery<>(query, parameterSets);
    }

    record PreparedQuery<C, P>(Query<C, P> query, List<P> parameterSets) {
    }

    record TimingReport(List<Measurement> measurements) {
    }

    record Measurement(String databaseId, String database, String backend, String queryId, String queryClass,
                       List<ParameterSetMeasurement> parameterSets) {
    }

    record ParameterSetMeasurement(Object params, List<Long> durationsNanos) {
    }
}
