package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Count products per supplier.
 */
public class Query18_map_reduce implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "Q18";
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
                MATCH (s:Supplier)<-[:product_supplier]-(p:Product)
                RETURN s.supplier_id AS supplierId, s.company_name AS supplier, count(p) AS productCount
                """)
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("supplierId").asObject(), row.get("supplier").asObject(),
                    row.get("productCount").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
