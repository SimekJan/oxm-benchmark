package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import dataset.northwind.neo4j.entities.Supplier;
import dataset.northwind.params.Q10_Params;
import org.springframework.data.neo4j.core.Neo4jTemplate;

import java.util.Map;

/**
 * Find the shortest path between two given suppliers.
 */
public class Query10_shortest_path implements Neo4jQuery<Q10_Params> {

    @Override
    public String id() {
        return "Q10";
    }

    @Override
    public Class<Q10_Params> parameterType() {
        return Q10_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Neo4jTemplate context, Q10_Params params) {
        return context.findAll(
            "MATCH (s1:Supplier {supplier_id: $from}), (s2:Supplier {supplier_id: $to}), " +
                "p = shortestPath((s1)-[:suppliers_relationships*1..10]->(s2)) " +
                "RETURN s1",
            Map.of("from", params.supplierIdFrom(), "to", params.supplierIdTo()),
            Supplier.class
        );
    }
}
