package dataset.northwind.hibernate.queries.complex;

import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import dataset.northwind.params.CQ6_Params;
import org.hibernate.Session;

/**
 * Count products in a price range per category.
 */
public class C_Query6_range_count implements HibernateQuery<CQ6_Params> {

    @Override
    public String id() {
        return "CQ6";
    }

    @Override
    public Class<CQ6_Params> parameterType() {
        return CQ6_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Session context, CQ6_Params params) {
        String hql = "SELECT p.category, COUNT(p) " +
            "FROM Products p " +
            "WHERE p.unitPrice BETWEEN :priceMin AND :priceMax " +
            "GROUP BY p.category";
        return context.createQuery(hql, Object[].class)
            .setParameter("priceMin", params.unitPriceFrom().doubleValue())
            .setParameter("priceMax", params.unitPriceTo().doubleValue())
            .getResultList();
    }
}
