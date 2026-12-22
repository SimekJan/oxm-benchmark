package dataset.northwind.mongo.queries.complex;

import com.mongodb.client.MongoCollection;
import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Order customers from most orders to least, including order count.
 */
public class C_Query3_group_by_sort_join implements MongoQuery<NoParams> {

    @Override
    public String id() {
        return "CQ3";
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
        MongoCollection<Document> customers = context.getCollection("customers");
        return customers.aggregate(List.of(
            new Document("$lookup", new Document("from", "orders")
                .append("localField", "customer_id").append("foreignField", "customer_id").append("as", "orders")),
            new Document("$addFields", new Document("orderCount", new Document("$size", "$orders"))),
            new Document("$project", new Document("_id", 0).append("customerId", "$customer_id")
                .append("companyName", "$company_name").append("orderCount", 1)),
            new Document("$sort", new Document("orderCount", -1))
        ), Document.class).into(new ArrayList<>());
    }
}
