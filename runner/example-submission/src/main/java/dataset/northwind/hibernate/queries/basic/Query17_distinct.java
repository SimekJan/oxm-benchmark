package dataset.northwind.hibernate.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Find distinct customer cities
 */
public class Query17_distinct implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "Q17";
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

        String hql = "SELECT DISTINCT (c.city) " +
            "FROM Customers c ";

        return session.createQuery(hql, String.class).getResultList();
    }
}
