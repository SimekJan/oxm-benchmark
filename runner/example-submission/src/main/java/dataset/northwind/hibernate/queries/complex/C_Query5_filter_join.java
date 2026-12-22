package dataset.northwind.hibernate.queries.complex;

import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import dataset.northwind.params.CQ5_Params;
import org.hibernate.Session;

/**
 * Join matching suppliers with their products.
 */
public class C_Query5_filter_join implements HibernateQuery<CQ5_Params> {

    @Override
    public String id() {
        return "CQ5";
    }

    @Override
    public Class<CQ5_Params> parameterType() {
        return CQ5_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Session context, CQ5_Params params) {
        String hql = "SELECT s.companyName, p.productName " +
            "FROM Suppliers s JOIN s.products p " +
            "WHERE s.city LIKE CONCAT(:startingLetter, '%') AND p.category = :category";
        return context.createQuery(hql, Object[].class)
            .setParameter("startingLetter", params.supplierCityStartingLetter().toString())
            .setParameter("category", params.productCategory())
            .getResultList();
    }
}
