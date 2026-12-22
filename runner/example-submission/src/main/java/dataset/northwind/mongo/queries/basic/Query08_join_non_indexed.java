package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.mongodb.client.model.Aggregates.*;
import static com.mongodb.client.model.Projections.*;

/**
 * Join customers and employees on non-indexed city.
 */
public class Query08_join_non_indexed implements MongoQuery<NoParams> {
    @Override
    public String id() {
        return "Q8";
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
        return context.getCollection("employees").aggregate(List.of(
            lookup("customers", "city", "city", "customer"),
            unwind("$customer"),
            project(fields(include("first_name", "last_name", "city"),
                computed("companyName", "$customer.company_name")))
        ), Document.class).into(new ArrayList<>());
    }
}
