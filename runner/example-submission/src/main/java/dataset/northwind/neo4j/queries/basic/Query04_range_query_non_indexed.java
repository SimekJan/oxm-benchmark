package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import dataset.northwind.neo4j.entities.Product;
import dataset.northwind.params.Q4_Params;

import java.util.Map;

/**
 * Get products in an inclusive non-indexed price range.
 */
public class Query04_range_query_non_indexed implements Neo4jQuery<Q4_Params> {

    @Override
    public String id() {
        return "Q4";
    }

    @Override
    public Class<Q4_Params> parameterType() {
        return Q4_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Neo4jTemplate context, Q4_Params params) {
        return context.findAll("MATCH (p:Product) WHERE p.unit_price >= $from AND p.unit_price <= $to RETURN p",
            Map.of("from", params.unitPriceFrom().doubleValue(), "to", params.unitPriceTo().doubleValue()),
            Product.class);
    }
}
