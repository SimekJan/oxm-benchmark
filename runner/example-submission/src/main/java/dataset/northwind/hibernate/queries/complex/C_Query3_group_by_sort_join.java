package dataset.northwind.hibernate.queries.complex;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Order customers from most orders to least, including order count.
 */
public class C_Query3_group_by_sort_join implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "CQ3";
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
        String hql = "SELECT c.customerId, c.companyName, COUNT(o.orderId) " +
            "FROM Customers c LEFT JOIN c.orders o " +
            "GROUP BY c.customerId, c.companyName " +
            "ORDER BY COUNT(o.orderId) DESC";
        return context.createQuery(hql, Object[].class).getResultList();
    }
}
