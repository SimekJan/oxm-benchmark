package dataset.northwind.mongo.queries.complex;

import com.mongodb.client.MongoCollection;
import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Join customers, employees, orders, products, and suppliers.
 */
public class C_Query8_multi_join implements MongoQuery<NoParams> {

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
    public Object run(MongoTemplate context, NoParams params) {
        MongoCollection<Document> suppliers = context.getCollection("suppliers");
        return suppliers.aggregate(List.of(
            new Document("$match", new Document("company_name", "BluePeak Industries")),
            new Document("$lookup", new Document("from", "products").append("localField", "supplier_id")
                .append("foreignField", "supplier_id").append("as", "product")),
            new Document("$unwind", "$product"),
            new Document("$match", new Document("product.product_name", "Steel Plate")),
            new Document("$lookup", new Document("from", "orders").append("localField", "product._id")
                .append("foreignField", "products").append("as", "order")),
            new Document("$unwind", "$order"),
            new Document("$lookup", new Document("from", "employees").append("localField", "order.employee_id")
                .append("foreignField", "employee_id").append("as", "employee")),
            new Document("$unwind", "$employee"),
            new Document("$match", new Document("employee.first_name", "Jeffrey")),
            new Document("$lookup", new Document("from", "customers").append("localField", "order.customer_id")
                .append("foreignField", "customer_id").append("as", "customer")),
            new Document("$unwind", "$customer"),
            new Document("$match", new Document("customer.company_name", "StoneBridge")),
            new Document("$project", new Document("_id", 0).append("customerName", "$customer.company_name")
                .append("employeeFirstName", "$employee.first_name").append("orderDate", "$order.order_date")
                .append("productName", "$product.product_name").append("supplierName", "$company_name"))
        ), Document.class).into(new ArrayList<>());
    }
}
