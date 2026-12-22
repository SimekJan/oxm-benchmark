package dataset.northwind.hibernate.queries.basic;

import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;
import dataset.northwind.params.Q10_Params;

/**
 * Find the shortest path between two given suppliers
 */
public class Query10_shortest_path implements HibernateQuery<Q10_Params> {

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
    public Object run(Session session, Q10_Params params) {

        String sql = """
                WITH RECURSIVE path AS (
                    SELECT
                        s.id,
                        s.company_name,
                        s.supplier_id,
                        ARRAY[s.id] AS path_ids,
                        CAST(ARRAY[s.company_name] AS varchar[]) AS path_nodes,
                        0 AS depth
                    FROM suppliers s
                    WHERE s.supplier_id = :fromSupplier
            
                    UNION ALL
            
                    SELECT
                        next.id,
                        next.company_name,
                        next.supplier_id,
                        p.path_ids || next.id,
                        p.path_nodes || next.company_name,
                        p.depth + 1
                    FROM path p
                    JOIN suppliers_relationships sr
                        ON sr.suppliers_from_supplier_id = p.supplier_id
                    JOIN suppliers next
                        ON next.supplier_id = sr.suppliers_to_supplier_id
                    WHERE p.depth < 10
                      AND NOT (next.id = ANY(p.path_ids))
                )
                SELECT array_to_string(path_nodes, ' -> ') AS path
                FROM path
                WHERE supplier_id = :toSupplier
                ORDER BY depth
                LIMIT 1
            """;

        return session.createNativeQuery(sql, String.class)
            .setParameter("fromSupplier", params.supplierIdFrom())
            .setParameter("toSupplier", params.supplierIdTo())
            .getResultList();
    }
}
