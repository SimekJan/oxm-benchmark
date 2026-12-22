package dataset.northwind.neo4j.queries.complex;

import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import dataset.northwind.params.CQ7_Params;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

import java.util.Map;

/**
 * Filter employees by name prefixes, city, birthdate, and hire date.
 */
public class C_Query7_multi_filter implements Neo4jQuery<CQ7_Params> {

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
    public Object run(Neo4jTemplate context, CQ7_Params params) {
        var query = PreparedQuery.queryFor(Object[].class)
            .withCypherQuery("""
                MATCH (e:Employee)
                WHERE e.first_name STARTS WITH $firstNamePrefix
                    AND e.last_name STARTS WITH $lastNamePrefix
                    AND e.city = $city
                    AND e.birth_date <= date($birthDate)
                    AND e.hire_date >= date($hireDate)
                RETURN e.first_name AS firstName, e.last_name AS lastName
                """)
            .withParameters(Map.of("firstNamePrefix", params.firstNameStartingLetter().toString(),
                "lastNamePrefix", params.lastNameStartingLetter().toString(), "city", params.cityName(),
                "birthDate", params.birthDate().toString(), "hireDate", params.hireDate().toString()))
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("firstName").asObject(), row.get("lastName").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
