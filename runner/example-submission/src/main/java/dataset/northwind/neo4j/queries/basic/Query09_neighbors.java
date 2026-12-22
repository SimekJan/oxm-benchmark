package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Find supplier connections up to two edges away.
 */
public class Query09_neighbors implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "Q9";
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
                MATCH (s:Supplier)-[:suppliers_relationships]->(other:Supplier)
                WHERE s <> other
                WITH DISTINCT s, other
                RETURN properties(s) AS supplier, properties(other) AS neighbor
                UNION ALL
                MATCH (s:Supplier)-[:suppliers_relationships]->(:Supplier)-[:suppliers_relationships]->(other:Supplier)
                WHERE s <> other
                WITH DISTINCT s, other
                RETURN properties(s) AS supplier, properties(other) AS neighbor
                """)
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("supplier").asObject(), row.get("neighbor").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
