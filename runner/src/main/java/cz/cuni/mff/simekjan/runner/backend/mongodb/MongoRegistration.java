package cz.cuni.mff.simekjan.runner.backend.mongodb;

import cz.cuni.mff.simekjan.runner.registration.QueryRegistration;
import cz.cuni.mff.simekjan.runner.registration.Submission;
import org.springframework.data.mongodb.core.mapping.Document;

import java.nio.file.Path;
import java.util.List;

/**
 * Spring Data MongoDB classes discovered from a submitted source tree.
 */
public final class MongoRegistration implements QueryRegistration, AutoCloseable {

    private final Path sourceDir;
    private final Path queryDir;
    private Submission submission;
    private Submission.Batch<MongoQuery<?>> batch;

    public MongoRegistration(Path sourceDir, Path queryDir) {
        this.sourceDir = sourceDir;
        this.queryDir = queryDir;
    }

    @Override
    public String backendId() {
        return "springdata-mongodb";
    }

    @Override
    public List<MongoQuery<?>> queries() {
        ensureSubmission();
        batch = submission.newBatch(query -> (MongoQuery<?>) query);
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
            submission = Submission.load(sourceDir, queryDir, MongoQuery.class,
                candidate -> candidate.isAnnotationPresent(Document.class));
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
