package dataset.northwind.mongo.queries.complex;

import com.mongodb.client.MongoCollection;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import dataset.northwind.params.CQ10_Params;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Return employee order, product, subordinate, and tenure statistics.
 */
public class C_Query10_employee_report implements MongoQuery<CQ10_Params> {
    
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
    public Object run(MongoTemplate context, CQ10_Params params) {
        MongoCollection<Document> employees = context.getCollection("employees");
        Date today = Date.from(params.today().atStartOfDay(ZoneOffset.UTC).toInstant());
        return employees.aggregate(List.of(
            new Document("$lookup", new Document("from", "orders").append("localField", "employee_id")
                .append("foreignField", "employee_id").append("as", "orders")),
            new Document("$lookup", new Document("from", "employees").append("localField", "employee_id")
                .append("foreignField", "reports_to").append("as", "subordinates")),
            new Document("$addFields", new Document("subordinateCount", new Document("$size", "$subordinates"))),
            new Document("$unwind", new Document("path", "$orders").append("preserveNullAndEmptyArrays", true)),
            new Document("$lookup", new Document("from", "products").append("localField", "orders.products")
                .append("foreignField", "_id").append("as", "products")),
            new Document("$addFields", new Document("orderTotal", new Document("$sum", "$products.unit_price"))),
            new Document("$group", new Document("_id", new Document("employeeId", "$employee_id")
                .append("orderId", "$orders.order_id"))
                .append("firstName", new Document("$first", "$first_name"))
                .append("lastName", new Document("$first", "$last_name"))
                .append("hireDate", new Document("$first", "$hire_date"))
                .append("birthDate", new Document("$first", "$birth_date"))
                .append("subordinateCount", new Document("$first", "$subordinateCount"))
                .append("orderCount", new Document("$sum", new Document("$cond", List.of(
                    new Document("$eq", List.of(new Document("$type", "$orders"), "object")), 1, 0))))
                .append("totalPrice", new Document("$sum", "$orderTotal"))),
            new Document("$group", new Document("_id", "$_id.employeeId")
                .append("firstName", new Document("$first", "$firstName"))
                .append("lastName", new Document("$first", "$lastName"))
                .append("hireDate", new Document("$first", "$hireDate"))
                .append("birthDate", new Document("$first", "$birthDate"))
                .append("subordinateCount", new Document("$first", "$subordinateCount"))
                .append("orderCount", new Document("$sum", "$orderCount"))
                .append("totalPrice", new Document("$sum", "$totalPrice"))),
            new Document("$project", new Document("_id", 0).append("employeeId", "$_id")
                .append("firstName", 1).append("lastName", 1).append("orderCount", 1)
                .append("totalPrice", 1).append("subordinateCount", 1)
                .append("yearsWorked", new Document("$dateDiff", new Document("startDate", "$hireDate")
                    .append("endDate", today).append("unit", "year")))
                .append("age", new Document("$dateDiff", new Document("startDate", "$birthDate")
                    .append("endDate", today).append("unit", "year"))))
        ), Document.class).into(new ArrayList<>());
    }
}
