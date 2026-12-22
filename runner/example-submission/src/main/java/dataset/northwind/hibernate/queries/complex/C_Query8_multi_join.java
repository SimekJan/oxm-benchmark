package dataset.northwind.hibernate.queries.complex;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Join customers, employees, orders, products, and suppliers.
 */
public class C_Query8_multi_join implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "CQ8";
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
    public Object run(Session context, NoParams params) {
        String hql = "SELECT c.companyName, e.firstName, o.orderDate, p.productName, s.companyName " +
            "FROM Suppliers s JOIN s.products p JOIN p.orders o " +
            "JOIN o.employee e JOIN o.customer c " +
            "WHERE s.companyName = 'BluePeak Industries' " +
            "AND p.productName = 'Steel Plate' " +
            "AND e.firstName = 'Jeffrey' AND c.companyName = 'StoneBridge'";
        return context.createQuery(hql, Object[].class).getResultList();
    }
}
