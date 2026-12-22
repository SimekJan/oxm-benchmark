package dataset.northwind.neo4j.queries.complex;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Join employees with orders, ordered by employee name.
 */
public class C_Query2_join_sort implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "CQ2";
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
                RETURN o.order_id AS orderId, e.first_name AS firstName, e.last_name AS lastName
                ORDER BY e.last_name, e.first_name
                """)
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("orderId").asObject(), row.get("firstName").asObject(), row.get("lastName").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
