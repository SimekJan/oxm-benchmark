package dataset.northwind.hibernate.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Find the most expensive product per category (maximum).
 */
public class Query06_max implements HibernateQuery<NoParams> {


    @Override
    public String id() {
        return "Q6";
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

        String hql = "SELECT p.category, MAX(p.unitPrice) " +
            "FROM Products p " +
            "GROUP BY p.category";

        return session.createQuery(hql, Object[].class).getResultList();
    }
}
