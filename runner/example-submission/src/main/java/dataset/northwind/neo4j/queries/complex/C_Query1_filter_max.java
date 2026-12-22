package dataset.northwind.neo4j.queries.complex;

import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import dataset.northwind.params.CQ1_Params;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Max price of products with a matching name prefix per category.
 */
public class C_Query1_filter_max implements Neo4jQuery<CQ1_Params> {

    @Override
    public String id() {
        return "CQ1";
    }

    @Override
    public Class<CQ1_Params> parameterType() {
        return CQ1_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Neo4jTemplate context, CQ1_Params params) {
        var query = PreparedQuery.queryFor(Object[].class)
            .withCypherQuery("MATCH (p:Product) WHERE p.product_name STARTS WITH $startingLetter " +
                "RETURN p.category AS category, max(p.unit_price) AS maxUnitPrice")
            .withParameters(java.util.Map.of("startingLetter", params.productNameStartingLetter().toString()))
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("category").asObject(), row.get("maxUnitPrice").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
