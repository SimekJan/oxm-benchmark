package dataset.northwind.mongo.queries.complex;

import com.mongodb.client.MongoCollection;
import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Order employees by order count, including employees with more than one order.
 */
public class C_Query4_group_by_having_sort implements MongoQuery<NoParams> {

    @Override
    public String id() {
        return "CQ4";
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
            new Document("$addFields", new Document("orderCount", new Document("$size", "$orders"))),
            new Document("$match", new Document("orderCount", new Document("$gt", 1))),
            new Document("$project", new Document("_id", 0).append("firstName", "$first_name")
                .append("lastName", "$last_name").append("orderCount", 1)),
            new Document("$sort", new Document("orderCount", -1))
        ), Document.class).into(new ArrayList<>());
    }
}
