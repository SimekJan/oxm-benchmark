package cz.cuni.mff.simekjan.runner.registration;

import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;

import java.nio.file.Path;
import java.util.List;

/**
 * Spring Data Neo4j classes discovered from a submitted source tree.
 */
public final class Neo4jRegistration implements QueryRegistration, AutoCloseable {

    private final Path sourceDir;
    private final Path queryDir;
    private Submission submission;
    private Submission.Batch<Neo4jQuery<?>> batch;

    public Neo4jRegistration(Path sourceDir, Path queryDir) {
        this.sourceDir = sourceDir;
        this.queryDir = queryDir;
    }

    @Override
    public String backendId() {
        return "springdata-neo4j";
    }

    @Override
    public List<Neo4jQuery<?>> queries() {
        if (submission == null) {
            submission = Submission.load(sourceDir, queryDir, Neo4jQuery.class, candidate -> false);
        }
        batch = submission.newBatch(Neo4jQuery.class::cast);
        return batch.queries();
    }

    @Override
    public List<Submission.Failure> failures() {
        if (batch == null) {
            throw new IllegalStateException("Queries have not been registered");
        }
        return batch.failures();
    }

    @Override
    public void close() {
        if (submission != null) {
            submission.close();
            submission = null;
            batch = null;
        }
    }
}
