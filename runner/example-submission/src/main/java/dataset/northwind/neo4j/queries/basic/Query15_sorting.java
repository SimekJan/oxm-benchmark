package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Sort products by non-indexed unit price.
 */
public class Query15_sorting implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "Q15";
    }

    @Override
    public Class<NoParams> parameterType() {
        return NoParams.class;
    }

    @Override
    public boolean isOrdered() {
        return true;
    }

    @Override
    public Object run(Neo4jTemplate context, NoParams params) {
        var query = PreparedQuery.queryFor(Object[].class)
            .withCypherQuery("""
                MATCH (p:Product)
                RETURN p.product_name AS productName, p.unit_price AS unitPrice
                ORDER BY unitPrice
                """)
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("productName").asObject(), row.get("unitPrice").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
