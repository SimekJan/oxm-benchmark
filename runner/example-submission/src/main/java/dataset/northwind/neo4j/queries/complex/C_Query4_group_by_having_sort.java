package dataset.northwind.neo4j.queries.complex;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Order employees by order count, including employees with more than one order.
 */
public class C_Query4_group_by_having_sort implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "CQ4";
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
                MATCH (o:Order)-[:orders_employee]->(e:Employee)
                WITH e, count(o) AS orderCount
                WHERE orderCount > 1
                RETURN e.first_name AS firstName, e.last_name AS lastName, orderCount
                ORDER BY orderCount DESC
                """)
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("firstName").asObject(), row.get("lastName").asObject(), row.get("orderCount").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
