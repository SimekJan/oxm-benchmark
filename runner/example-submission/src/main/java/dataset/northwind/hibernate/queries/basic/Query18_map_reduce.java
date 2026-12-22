package dataset.northwind.hibernate.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Number of products by supplier
 */
public class Query18_map_reduce implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "Q18";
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

        String hql = "SELECT s.supplierId, s.companyName, COUNT(*) " +
            "FROM Suppliers s " +
            "       JOIN Products p ON s = p.supplier " +
            "GROUP BY s.supplierId, s.companyName";

        return session.createQuery(hql, Object[].class).getResultList();
    }
}

/*
    This is not a true map-reduce
    Included only for comparison
*/
