package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Find the most expensive product per category.
 */
public class Query06_max implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "Q6";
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
        var query = PreparedQuery.queryFor(Object[].class)
            .withCypherQuery("MATCH (p:Product) RETURN p.category AS category, max(p.unit_price) AS maxPrice")
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("category").asObject(), row.get("maxPrice").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
