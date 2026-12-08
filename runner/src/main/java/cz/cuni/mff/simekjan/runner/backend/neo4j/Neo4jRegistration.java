package cz.cuni.mff.simekjan.runner.backend.neo4j;

import cz.cuni.mff.simekjan.runner.registration.QueryRegistration;
import cz.cuni.mff.simekjan.runner.registration.Submission;
import org.springframework.data.neo4j.core.schema.Node;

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
        ensureSubmission();
        batch = submission.newBatch(query -> (Neo4jQuery<?>) query);
        return batch.queries();
    }

    @Override
    public List<Class<?>> mappedClasses() {
        ensureSubmission();
        return submission.mappedClasses();
    }

    @Override
    public List<Submission.Failure> failures() {
        if (batch == null) {
            throw new IllegalStateException("Queries have not been registered");
        }
        return batch.failures();
    }

    private void ensureSubmission() {
        if (submission == null) {
            submission = Submission.load(sourceDir, queryDir, Neo4jQuery.class,
                candidate -> candidate.isAnnotationPresent(Node.class));
        }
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
