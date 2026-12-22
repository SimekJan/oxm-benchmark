package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Find cities present in both customers and suppliers.
 */
public class Query13_intersect implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "Q13";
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
                WHERE EXISTS {
                    MATCH (s:Supplier)
                    WHERE s.city = c.city OR (s.city IS NULL AND c.city IS NULL)
                }
                RETURN DISTINCT c.city AS city
                """)
            .usingMappingFunction(() -> (types, row) -> new Object[]{row.get("city").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults().stream()
            .map(row -> (String) row[0]).toList();
    }
}
