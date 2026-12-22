package dataset.northwind.hibernate.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Products based on unit price
 * (not indexed column)
 */
public class Query15_sorting implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "Q15";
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

        String hql = "SELECT p.productName, p.unitPrice " +
            "FROM Products p " +
            "ORDER BY p.unitPrice";

        return session.createQuery(hql, Object[].class).getResultList();
    }
}
