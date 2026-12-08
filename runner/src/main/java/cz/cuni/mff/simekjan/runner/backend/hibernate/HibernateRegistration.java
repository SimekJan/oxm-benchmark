package cz.cuni.mff.simekjan.runner.backend.hibernate;

import cz.cuni.mff.simekjan.runner.registration.QueryRegistration;
import cz.cuni.mff.simekjan.runner.registration.Submission;
import jakarta.persistence.Entity;

import java.nio.file.Path;
import java.util.List;

/**
 * Hibernate classes discovered from a submitted source tree.
 */
public final class HibernateRegistration implements QueryRegistration, AutoCloseable {
    
    private final Path sourceDir;
    private final Path queryDir;
    private Submission submission;
    private Submission.Batch<HibernateQuery<?>> batch;

    public HibernateRegistration(Path sourceDir) {
        this(sourceDir, Path.of("."));
    }

    public HibernateRegistration(Path sourceDir, Path queryDir) {
        this.sourceDir = sourceDir;
        this.queryDir = queryDir;
    }

    @Override
    public String backendId() {
        return "hibernate";
    }

    @Override
    public List<HibernateQuery<?>> queries() {
        ensureSubmission();
        batch = submission.newBatch(query -> (HibernateQuery<?>) query);
        return batch.queries();
    }

    public List<Class<?>> entities() {
        ensureSubmission();
        return submission.mappedClasses();
    }

    @Override
    public List<Class<?>> mappedClasses() {
        return entities();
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
            submission = Submission.load(sourceDir, queryDir, HibernateQuery.class,
                candidate -> candidate.isAnnotationPresent(Entity.class));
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
