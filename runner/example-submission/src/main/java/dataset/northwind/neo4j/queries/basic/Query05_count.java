package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Count the number of employees per city.
 */
public class Query05_count implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "Q5";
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
            .withCypherQuery("MATCH (e:Employee) RETURN e.city AS city, count(e) AS count")
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("city").asObject(), row.get("count").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
