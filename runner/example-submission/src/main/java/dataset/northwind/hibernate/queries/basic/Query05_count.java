package dataset.northwind.hibernate.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Count the number of employees per city.
 */
public class Query05_count implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "Q5";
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

        String hql = "SELECT e.city, COUNT(e) " +
            "FROM Employees e " +
            "GROUP BY e.city";

        return session.createQuery(hql, Object[].class).getResultList();
    }
}
