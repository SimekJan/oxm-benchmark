package dataset.northwind.neo4j.queries.complex;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Order customers from most orders to least, including order count.
 */
public class C_Query3_group_by_sort_join implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "CQ3";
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
                MATCH (c:Customer)
                OPTIONAL MATCH (o:Order)-[:orders_customer]->(c)
                RETURN c.company_name AS companyName, c.customer_id AS customerId, count(o) AS orderCount
                ORDER BY orderCount DESC
                """)
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("companyName").asObject(), row.get("customerId").asObject(), row.get("orderCount").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
