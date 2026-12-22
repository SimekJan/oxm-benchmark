package dataset.northwind.hibernate.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Find all cities in Customers and Suppliers (in either)
 */
public class Query12_union implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "Q12";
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
            "UNION " +
            "SELECT c.city " +
            "FROM Customers c ";

        return session.createNativeQuery(sql, String.class).getResultList();
    }
}
