package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.mongodb.client.model.Accumulators.max;
import static com.mongodb.client.model.Aggregates.group;

/**
 * Find the maximum product price per category.
 */
public class Query06_max implements MongoQuery<NoParams> {
    @Override
    public String id() {
        return "Q6";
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
        return context.getCollection("products")
            .aggregate(List.of(group("$category", max("maxPrice", "$unit_price"))), Document.class)
            .into(new ArrayList<>());
    }
}
