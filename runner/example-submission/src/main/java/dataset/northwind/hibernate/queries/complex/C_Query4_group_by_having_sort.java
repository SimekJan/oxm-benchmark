package dataset.northwind.hibernate.queries.complex;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Order employees by order count, including employees with more than one order.
 */
public class C_Query4_group_by_having_sort implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "CQ4";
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
        String hql = "SELECT e.firstName, e.lastName, COUNT(o.orderId) " +
            "FROM Employees e JOIN e.orders o " +
            "GROUP BY e.employeeId, e.firstName, e.lastName " +
            "HAVING COUNT(o.orderId) > 1 " +
            "ORDER BY COUNT(o.orderId) DESC";
        return context.createQuery(hql, Object[].class).getResultList();
    }
}
