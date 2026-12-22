package dataset.northwind.neo4j.queries.complex;

import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import dataset.northwind.params.CQ10_Params;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

import java.util.Map;

/**
 * Return employee order, product, subordinate, and tenure statistics.
 */
public class C_Query10_employee_report implements Neo4jQuery<CQ10_Params> {

    @Override
    public String id() {
        return "CQ10";
    }

    @Override
    public Class<CQ10_Params> parameterType() {
        return CQ10_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(Neo4jTemplate context, CQ10_Params params) {
        var query = PreparedQuery.queryFor(Object[].class)
            .withCypherQuery("""
                MATCH (e:Employee)
                CALL {
                    WITH e
                    OPTIONAL MATCH (e)<-[:orders_employee]-(o:Order)
                    RETURN count(o) AS orderCount
                }
                CALL {
                    WITH e
                    OPTIONAL MATCH (e)<-[:orders_employee]-(o:Order)-[:order_product_relationships]->(p:Product)
                    RETURN sum(p.unit_price) AS totalPrice
                }
                CALL {
                    WITH e
                    OPTIONAL MATCH (s:Employee)-[:employee_reports_to]->(e)
                    RETURN count(s) AS subordinateCount
                }
                RETURN e.employee_id AS employeeId, e.first_name AS firstName, e.last_name AS lastName,
                    orderCount, totalPrice, subordinateCount,
                    duration.between(date(e.hire_date), date($currentDate)).years AS yearsWorked,
                    duration.between(date(e.birth_date), date($currentDate)).years AS age
                """)
            .withParameters(Map.of("currentDate", params.today().toString()))
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("employeeId").asObject(), row.get("firstName").asObject(),
                    row.get("lastName").asObject(), row.get("orderCount").asObject(),
                    row.get("totalPrice").asObject(), row.get("subordinateCount").asObject(),
                    row.get("yearsWorked").asObject(), row.get("age").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
