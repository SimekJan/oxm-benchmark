package dataset.northwind.hibernate.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

/**
 * Find all Customers without an order (all customers - (diff) customer_ids in orders)
 * This is not a best example for set operation, there are better alternatives for this task
 * like NOT EXIST / LEFT JOIN
 */
public class Query14_diff implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "Q14";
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

        String hql = """
                SELECT c.companyName
                FROM Customers c
                WHERE NOT EXISTS (
                    SELECT 1
                    FROM Orders o
                    WHERE o.customer.id = c.id
                )
            """;

        return session.createQuery(hql, String.class).getResultList();
    }
}
