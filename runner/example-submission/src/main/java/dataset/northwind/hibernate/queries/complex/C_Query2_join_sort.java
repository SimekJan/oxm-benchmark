package dataset.northwind.hibernate.queries.complex;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Join employees with orders, ordered by employee name.
 */
public class C_Query2_join_sort implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "CQ2";
    }

    @Override
    public Class<NoParams> parameterType() {
        return NoParams.class;
    }

    @Override
    public boolean isOrdered() {
        return true;
    }

    @Override
    public Object run(Session context, NoParams params) {
        String hql = "SELECT o.orderId, e.firstName, e.lastName " +
            "FROM Employees e JOIN e.orders o " +
            "ORDER BY e.lastName, e.firstName";
        return context.createQuery(hql, Object[].class).getResultList();
    }
}
