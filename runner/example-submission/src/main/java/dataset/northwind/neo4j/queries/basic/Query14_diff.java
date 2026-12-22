package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Find customers without an order.
 */
public class Query14_diff implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "Q14";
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
            .withCypherQuery("""
                MATCH (c:Customer)
                WHERE NOT EXISTS { MATCH (:Order)-[:orders_customer]->(c) }
                RETURN c.company_name AS companyName
                """)
            .usingMappingFunction(() -> (types, row) -> new Object[]{row.get("companyName").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults().stream()
            .map(row -> (String) row[0]).toList();
    }
}
