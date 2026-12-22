package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import dataset.northwind.neo4j.entities.Employee;
import dataset.northwind.params.Q2_Params;

import java.util.Map;

/**
 * Get employees by the non-indexed first name.
 */
public class Query02_select_non_indexed implements Neo4jQuery<Q2_Params> {

    @Override
    public String id() {
        return "Q2";
    }

    @Override
    public Class<Q2_Params> parameterType() {
        return Q2_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Neo4jTemplate context, Q2_Params params) {
        return context.findAll("MATCH (e:Employee) WHERE e.first_name = $firstName RETURN e",
            Map.of("firstName", params.firstName()), Employee.class);
    }
}
