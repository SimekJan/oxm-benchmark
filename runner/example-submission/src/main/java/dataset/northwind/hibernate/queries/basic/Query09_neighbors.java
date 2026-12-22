package dataset.northwind.hibernate.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import org.hibernate.Session;

import java.util.List;

/**
 * Find all direct and indirect connections between suppliers (max depth = 2).
 */
public class Query09_neighbors implements HibernateQuery<NoParams> {

    @Override
    public String id() {
        return "Q9";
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

        // Depth 1
        String hql1 = """
            SELECT DISTINCT s, o1
            FROM Suppliers s
            JOIN s.suppliesTo o1
            WHERE s.id <> o1.id
            """;

        List<Object[]> results1 = session.createQuery(hql1, Object[].class).getResultList();

        // Depth 2
        String hql2 = """
                SELECT DISTINCT s, o2
                FROM Suppliers s
                JOIN s.suppliesTo o1
                JOIN o1.suppliesTo o2
                WHERE s.id <> o2.id
            """;

        List<Object[]> results2 = session.createQuery(hql2, Object[].class).getResultList();

        results1.addAll(results2);
        return results1;
    }
}
