package dataset.northwind.hibernate.queries.complex;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Select products priced at or below the average product price.
 */
public class C_Query9_subquery implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "CQ9";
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
        String hql = "SELECT p.productName FROM Products p " +
            "WHERE p.unitPrice <= (SELECT AVG(p2.unitPrice) FROM Products p2)";
        return context.createQuery(hql, String.class).getResultList();
    }
}
