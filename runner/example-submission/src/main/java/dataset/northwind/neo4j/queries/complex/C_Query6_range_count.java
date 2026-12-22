package dataset.northwind.neo4j.queries.complex;

import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import dataset.northwind.params.CQ6_Params;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

import java.util.Map;

/**
 * Count products in a price range per category.
 */
public class C_Query6_range_count implements Neo4jQuery<CQ6_Params> {

    @Override
    public String id() {
        return "CQ6";
    }

    @Override
    public Class<CQ6_Params> parameterType() {
        return CQ6_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Neo4jTemplate context, CQ6_Params params) {
        var query = PreparedQuery.queryFor(Object[].class)
            .withCypherQuery("""
                MATCH (p:Product)
                WHERE p.unit_price >= $min AND p.unit_price <= $max
                RETURN p.category AS category, count(p) AS productCount
                """)
            .withParameters(Map.of("min", params.unitPriceFrom().doubleValue(), "max", params.unitPriceTo().doubleValue()))
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("category").asObject(), row.get("productCount").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
