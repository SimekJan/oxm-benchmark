package dataset.northwind.mongo.queries.complex;

import com.mongodb.client.MongoCollection;
import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Join employees with orders, ordered by employee name.
 */
public class C_Query2_join_sort implements MongoQuery<NoParams> {

    @Override
    public String id() {
        return "CQ2";
    }

    @Override
    public Class<NoParams> parameterType() {
        return NoParams.class;
    }

    @Override
    public boolean isOrdered() {
        return true;
    }

    @Override
    public Object run(MongoTemplate context, NoParams params) {
        MongoCollection<Document> employees = context.getCollection("employees");
        return employees.aggregate(List.of(
            new Document("$lookup", new Document("from", "orders")
                .append("localField", "employee_id").append("foreignField", "employee_id").append("as", "orders")),
            new Document("$unwind", "$orders"),
            new Document("$project", new Document("_id", 0)
                .append("orderId", "$orders.order_id").append("firstName", "$first_name").append("lastName", "$last_name")),
            new Document("$sort", new Document("lastName", 1).append("firstName", 1))
        ), Document.class).into(new ArrayList<>());
    }
}
