package dataset.northwind.neo4j.queries.complex;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.neo4j.Neo4jQuery;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import org.springframework.data.neo4j.core.PreparedQuery;

/**
 * Join customers, employees, orders, products, and suppliers.
 */
public class C_Query8_multi_join implements Neo4jQuery<NoParams> {

    @Override
    public String id() {
        return "CQ8";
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
    public Object run(Neo4jTemplate context, NoParams params) {
        var query = PreparedQuery.queryFor(Object[].class)
            .withCypherQuery("""
                MATCH (s:Supplier)<-[:product_supplier]-(p:Product)
                MATCH (p)<-[:order_product_relationships]-(o:Order)
                MATCH (o)-[:orders_employee]->(e:Employee)
                MATCH (o)-[:orders_customer]->(c:Customer)
                WHERE s.company_name = 'BluePeak Industries'
                    AND p.product_name = 'Steel Plate'
                    AND e.first_name = 'Jeffrey'
                    AND c.company_name = 'StoneBridge'
                RETURN c.company_name AS customerName, e.first_name AS employeeFirstName,
                    o.order_date AS orderDate, p.product_name AS productName, s.company_name AS supplierName
                """)
            .usingMappingFunction(() -> (types, row) ->
                new Object[]{row.get("customerName").asObject(), row.get("employeeFirstName").asObject(),
                    row.get("orderDate").asObject(), row.get("productName").asObject(), row.get("supplierName").asObject()})
            .build();
        return context.toExecutableQuery(query).getResults();
    }
}
