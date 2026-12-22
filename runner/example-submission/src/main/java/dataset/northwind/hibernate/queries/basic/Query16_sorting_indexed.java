package dataset.northwind.hibernate.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Sort products based on product_id
 * (indexed column)
 */
public class Query16_sorting_indexed implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "Q16";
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

        String hql = "SELECT p.productId, p.productName " +
            "FROM Products p " +
            "ORDER BY p.productId";

        return session.createQuery(hql, Object[].class).getResultList();
    }
}
