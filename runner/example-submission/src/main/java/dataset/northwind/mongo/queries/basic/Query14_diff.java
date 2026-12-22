package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.mongodb.client.model.Aggregates.*;
import static com.mongodb.client.model.Projections.include;

/**
 * Find customers without an order.
 */
public class Query14_diff implements MongoQuery<NoParams> {
    @Override
    public String id() {
        return "Q14";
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
        return context.getCollection("customers").aggregate(List.of(
            lookup("orders", "customer_id", "customer_id", "orders"),
            match(new Document("orders.0", new Document("$exists", false))),
            project(include("company_name"))
        ), Document.class).into(new ArrayList<>());
    }
}
