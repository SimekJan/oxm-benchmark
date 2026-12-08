package cz.cuni.mff.simekjan.runner.backend.neo4j;

import cz.cuni.mff.simekjan.runner.spi.Backend;
import cz.cuni.mff.simekjan.runner.spi.ContextFactory;
import cz.cuni.mff.simekjan.runner.spi.QueryContext;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.GraphDatabase;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.mapping.Neo4jMappingContext;
import org.springframework.data.neo4j.core.transaction.Neo4jTransactionManager;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Spring Data Neo4j backend implementation.
 */
public class Neo4jBackend implements Backend {

    /**
     * {@inheritDoc}
     */
    @Override
    public String id() {
        return "springdata-neo4j";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ContextFactory createContextFactory(Map<String, String> connection, List<Class<?>> mappedClasses) {
        String uri = connection.get("connection");
        if (uri == null || uri.isBlank()) {
            throw new IllegalArgumentException("Neo4j connection address is required");
        }
        String username = connection.get("username");
        String password = connection.get("password");
        if ((username == null) != (password == null)
            || (username != null && (username.isBlank() || password.isBlank()))) {
            throw new IllegalArgumentException("Neo4j username and password must both be provided");
        }
        var auth = username == null ? AuthTokens.none() : AuthTokens.basic(username, password);
        var driver = GraphDatabase.driver(uri, auth);
        Neo4jTemplate template;
        try {
            var mappingContext = new Neo4jMappingContext();
            mappingContext.setInitialEntitySet(Set.copyOf(mappedClasses));
            mappingContext.afterPropertiesSet();
            template = new Neo4jTemplate(Neo4jClient.create(driver), mappingContext,
                new Neo4jTransactionManager(driver));
        } catch (RuntimeException | Error failure) {
            try {
                driver.close();
            } catch (RuntimeException | Error cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }

        return new ContextFactory() {
            @Override
            public QueryContext open() {
                return new QueryContext() {
                    @Override
                    public Neo4jTemplate value() {
                        return template;
                    }

                    @Override
                    public void close() {
                        // The template and driver are shared and owned by the factory.
                    }
                };
            }

            @Override
            public void close() {
                driver.close();
            }
        };
    }
}
