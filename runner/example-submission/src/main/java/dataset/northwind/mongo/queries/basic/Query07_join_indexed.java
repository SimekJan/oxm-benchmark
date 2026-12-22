package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.mongodb.client.model.Aggregates.lookup;
import static com.mongodb.client.model.Aggregates.unwind;

/**
 * Join orders with employees on indexed employee ID.
 */
public class Query07_join_indexed implements MongoQuery<NoParams> {
    @Override
    public String id() {
        return "Q7";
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
        return context.getCollection("orders")
            .aggregate(List.of(
                lookup("employees", "employee_id", "employee_id", "employee"),
                unwind("$employee")
            ), Document.class)
            .into(new ArrayList<>());
    }
}
