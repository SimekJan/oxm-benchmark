package dataset.northwind.neo4j.queries.complex;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Select products priced at or below the average product price.
 */
public class C_Query9_subquery implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "CQ9";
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
        var query = PreparedQuery.queryFor(String.class)
            .withCypherQuery("""
                MATCH (p:Product)
                WITH avg(p.unit_price) AS avgPrice
                MATCH (p:Product)
                WHERE p.unit_price <= avgPrice
                RETURN p.product_name AS productName
                """)
            .usingMappingFunction(() -> (types, row) -> row.get("productName").asString())
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
