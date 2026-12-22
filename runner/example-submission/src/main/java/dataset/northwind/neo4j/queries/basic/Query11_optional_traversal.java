package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import dataset.northwind.neo4j.entities.Supplier;
import org.springframework.data.neo4j.core.Neo4jTemplate;

/**
 * Get all suppliers and their outgoing supplier count, including zero.
 */
public class Query11_optional_traversal implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "Q11";
    }

    @Override
    public Class<NoParams> parameterType() {
        return NoParams.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Neo4jTemplate context, NoParams params) {
        return context.findAll(
            "MATCH (s:Supplier) OPTIONAL MATCH (s)-[:suppliers_relationships]->(sub:Supplier) " +
                "RETURN s",
            Supplier.class
        );
    }
}
