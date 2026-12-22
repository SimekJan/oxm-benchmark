package dataset.northwind.neo4j.queries.complex;

import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import dataset.northwind.params.CQ5_Params;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

import java.util.Map;

/**
 * Join matching suppliers with their products.
 */
public class C_Query5_filter_join implements Neo4jQuery<CQ5_Params> {

    @Override
    public String id() {
        return "CQ5";
    }

    @Override
    public Class<CQ5_Params> parameterType() {
        return CQ5_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Neo4jTemplate context, CQ5_Params params) {
        var query = PreparedQuery.queryFor(Object[].class)
            .withCypherQuery("""
                MATCH (p:Product)-[:product_supplier]->(s:Supplier)
                WHERE s.city STARTS WITH $startingLetter AND p.category = $category
                RETURN p.product_name AS productName, s.company_name AS companyName
                """)
            .withParameters(Map.of("startingLetter", params.supplierCityStartingLetter().toString(),
                "category", params.productCategory()))
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("productName").asObject(), row.get("companyName").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
