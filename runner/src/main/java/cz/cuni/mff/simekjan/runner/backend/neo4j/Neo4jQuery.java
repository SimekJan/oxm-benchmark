package cz.cuni.mff.simekjan.runner.backend.neo4j;

import cz.cuni.mff.simekjan.runner.api.Query;
import org.springframework.data.neo4j.core.Neo4jTemplate;

/**
 * Query using a Spring Data Neo4j template.
 *
 * @param <P> query parameter type
 */
public interface Neo4jQuery<P> extends Query<Neo4jTemplate, P> {

    @Override
    default Class<Neo4jTemplate> contextType() {
        return Neo4jTemplate.class;
    }
}
