package dataset.northwind.hibernate.queries.complex;

import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import dataset.northwind.params.CQ10_Params;
import org.hibernate.Session;

/**
 * Return employee order, product, subordinate, and tenure statistics.
 */
public class C_Query10_employee_report implements HibernateQuery<CQ10_Params> {

    @Override
    public String id() {
        return "CQ10";
    }

    @Override
    public Class<CQ10_Params> parameterType() {
        return CQ10_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Session context, CQ10_Params params) {
        String sql = "SELECT e.employee_id, e.first_name, e.last_name, " +
            "(SELECT COUNT(*) FROM orders o WHERE o.employee_id = e.employee_id), " +
            "(SELECT SUM(p.unit_price) FROM orders o " +
            "JOIN order_product_relationships op ON op.orders_order_id = o.order_id " +
            "JOIN products p ON p.product_id = op.products_product_id " +
            "WHERE o.employee_id = e.employee_id), " +
            "(SELECT COUNT(*) FROM employees s WHERE s.reports_to = e.employee_id), " +
            "EXTRACT(YEAR FROM AGE(CAST(:today AS DATE), e.hire_date)), " +
            "EXTRACT(YEAR FROM AGE(CAST(:today AS DATE), e.birth_date)) " +
            "FROM employees e";
        return context.createNativeQuery(sql, Object[].class)
            .setParameter("today", params.today())
            .getResultList();
    }
}
