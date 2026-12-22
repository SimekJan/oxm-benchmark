package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import dataset.northwind.neo4j.entities.Employee;
import dataset.northwind.params.Q1_Params;

import java.util.Map;

/**
 * Get an employee by the indexed employee ID.
 */
public class Query01_select_indexed implements Neo4jQuery<Q1_Params> {

    @Override
    public String id() {
        return "Q1";
    }

    @Override
    public Class<Q1_Params> parameterType() {
        return Q1_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Neo4jTemplate context, Q1_Params params) {
        return context.findOne("MATCH (e:Employee) WHERE e.employee_id = $id RETURN e",
            Map.of("id", params.employeeId()), Employee.class).orElse(null);
    }
}
