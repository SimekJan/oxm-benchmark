package dataset.northwind.hibernate.queries.complex;

import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import dataset.northwind.params.CQ1_Params;
import org.hibernate.Session;

/**
 * Max price of products with a matching name prefix per category.
 */
public class C_Query1_filter_max implements HibernateQuery<CQ1_Params> {

    @Override
    public String id() {
        return "CQ1";
    }

    @Override
    public Class<CQ1_Params> parameterType() {
        return CQ1_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Session context, CQ1_Params params) {
        String hql = "SELECT p.category, MAX(p.unitPrice) " +
            "FROM Products p " +
            "WHERE p.productName LIKE CONCAT(:startingLetter, '%') " +
            "GROUP BY p.category";
        return context.createQuery(hql, Object[].class)
            .setParameter("startingLetter", params.productNameStartingLetter().toString())
            .getResultList();
    }
}
