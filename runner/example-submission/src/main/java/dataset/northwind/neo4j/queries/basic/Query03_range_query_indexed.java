package dataset.northwind.neo4j.queries.basic;

import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import dataset.northwind.neo4j.entities.Employee;
import dataset.northwind.params.Q3_Params;

import java.util.Map;

/**
 * Get employees in an inclusive indexed employee ID range.
 */
public class Query03_range_query_indexed implements Neo4jQuery<Q3_Params> {

    @Override
    public String id() {
        return "Q3";
    }

    @Override
    public Class<Q3_Params> parameterType() {
        return Q3_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Neo4jTemplate context, Q3_Params params) {
        return context.findAll("MATCH (e:Employee) WHERE e.employee_id >= $from AND e.employee_id <= $to RETURN e",
            Map.of("from", params.employeeIdFrom(), "to", params.employeeIdTo()), Employee.class);
    }
}
