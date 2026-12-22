package dataset.northwind.hibernate.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Get all suppliers and their supplier count (even if 0)
 */
public class Query11_optional_traversal implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "Q11";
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
    public Object run(Session session, NoParams params) {

        String sql = """
                SELECT
                    s.supplier_id AS supplier_id,
                    s.company_name AS supplier,
                    COUNT(sr.suppliers_to_supplier_id) AS supplied_count
                FROM suppliers s
                LEFT JOIN suppliers_relationships sr
                    ON sr.suppliers_from_supplier_id = s.supplier_id
                GROUP BY s.supplier_id, s.company_name;
            """;

        return session.createNativeQuery(sql, Object[].class).getResultList();
    }
}
