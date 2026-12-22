package dataset.northwind.hibernate.queries.complex;

import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateQuery;
import dataset.northwind.params.CQ7_Params;
import org.hibernate.Session;

/**
 * Filter employees by name prefixes, city, birth date, and hire date.
 */
public class C_Query7_multi_filter implements HibernateQuery<CQ7_Params> {

    @Override
    public String id() {
        return "CQ7";
    }

    @Override
    public Class<CQ7_Params> parameterType() {
        return CQ7_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Session context, CQ7_Params params) {
        String hql = "SELECT e.firstName, e.lastName FROM Employees e " +
            "WHERE e.firstName LIKE CONCAT(:firstNamePrefix, '%') " +
            "AND e.lastName LIKE CONCAT(:lastNamePrefix, '%') " +
            "AND e.city = :city " +
            "AND e.birthDate <= :birthDate " +
            "AND e.hireDate >= :hireDate";
        return context.createQuery(hql, Object[].class)
            .setParameter("firstNamePrefix", params.firstNameStartingLetter().toString())
            .setParameter("lastNamePrefix", params.lastNameStartingLetter().toString())
            .setParameter("city", params.cityName())
            .setParameter("birthDate", params.birthDate())
            .setParameter("hireDate", params.hireDate())
            .getResultList();
    }
}
