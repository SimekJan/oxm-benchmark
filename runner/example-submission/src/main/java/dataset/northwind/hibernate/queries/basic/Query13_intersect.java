package dataset.northwind.hibernate.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Find all cities in both Customers and Suppliers
 */
public class Query13_intersect implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "Q13";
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

        String sql = "SELECT s.city " +
            "FROM Suppliers s " +
            "INTERSECT " +
            "SELECT c.city " +
            "FROM Customers c ";

        return session.createNativeQuery(sql, String.class).getResultList();
    }
}
