package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Join customers and employees on city.
 */
public class Query08_join_non_indexed implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "Q8";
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
                MATCH (c:Customer), (e:Employee)
                WHERE c.city = e.city
                RETURN c.company_name AS companyName, c.city AS city,
                       e.first_name AS firstName, e.last_name AS lastName
                """)
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("companyName").asObject(), row.get("city").asObject(),
                    row.get("firstName").asObject(), row.get("lastName").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
