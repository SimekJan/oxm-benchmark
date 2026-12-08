package cz.cuni.mff.simekjan.runner.registration;

import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateRegistration;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoRegistration;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jRegistration;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Resolves backend registrations for configured database entries.
 */
public final class RegistrationRegistry implements AutoCloseable {

    private final Map<String, QueryRegistration> registrations;

    public RegistrationRegistry(Path sourceDir) {
        this(sourceDir, Path.of("."), Path.of("."), Path.of("."));
    }

    public RegistrationRegistry(Path sourceDir, Path hibernateQueryDir, Path mongoQueryDir, Path neo4jQueryDir) {
        this(List.of(new HibernateRegistration(sourceDir, hibernateQueryDir),
            new MongoRegistration(sourceDir, mongoQueryDir), new Neo4jRegistration(sourceDir, neo4jQueryDir)));
    }

    public RegistrationRegistry(List<? extends QueryRegistration> registrations) {
        Map<String, QueryRegistration> byId = new HashMap<>();
        for (QueryRegistration registration : registrations) {
            if (byId.putIfAbsent(registration.backendId(), registration) != null) {
                throw new IllegalArgumentException("Duplicate backend registration: " + registration.backendId());
            }
        }
        this.registrations = Map.copyOf(byId);
    }

    public QueryRegistration get(String backendId) {
        QueryRegistration registration = registrations.get(backendId);
        if (registration == null) {
            throw new IllegalArgumentException("Unknown backend registration: " + backendId);
        }
        return registration;
    }

    @Override
    public void close() throws Exception {
        for (QueryRegistration registration : registrations.values()) {
            if (registration instanceof AutoCloseable closeable) {
                closeable.close();
            }
        }
    }
}
