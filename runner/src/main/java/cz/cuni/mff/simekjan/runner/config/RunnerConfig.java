package cz.cuni.mff.simekjan.runner.config;

import org.jspecify.annotations.NonNull;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Settings for a benchmark run.
 *
 * @param numberOfRuns measured repetitions per query
 * @param warmupRuns   discarded warm-up repetitions per query (0 disables)
 * @param queries      selected query IDs; empty selects all
 * @param paramsFile   path to query parameters
 * @param sourceDir    root of submitted Java sources
 * @param hibernateQueryDir Hibernate query discovery directory relative to sourceDir
 * @param mongoQueryDir Mongo query discovery directory relative to sourceDir
 * @param neo4jQueryDir Neo4j query discovery directory relative to sourceDir
 * @param timeoutMs    requested query timeout in milliseconds
 * @param outputDir    report directory
 * @param databases    selected database entries
 */
public record RunnerConfig(
    int numberOfRuns,
    int warmupRuns,
    List<String> queries,
    Path paramsFile,
    Path sourceDir,
    Path hibernateQueryDir,
    Path mongoQueryDir,
    Path neo4jQueryDir,
    long timeoutMs,
    Path outputDir,
    List<Database> databases
) {

    /**
     * Settings for a database and backend combination.
     *
     * @param id                  unique runner database entry identifier
     * @param database            enabled logical database name
     * @param backend             backend identifier
     * @param connection          backend connection settings
     */
    public record Database(
        String id,
        String database,
        String backend,
        Map<String, String> connection
    ) {
        @Override
        @NonNull
        public String toString() {
            return "Database[id=" + id + ", database=" + database + ", backend=" + backend
                + ", connection=<redacted>]";
        }
    }
}
