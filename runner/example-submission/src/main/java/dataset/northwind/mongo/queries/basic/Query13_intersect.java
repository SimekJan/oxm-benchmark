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
 * Find cities in both customers and suppliers.
 */
public class Query13_intersect implements MongoQuery<NoParams> {
    @Override
    public String id() {
        return "Q13";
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
            project(include("city")),
            lookup("suppliers", "city", "city", "match"),
            match(new Document("match.0", new Document("$exists", true))),
            group("$city")
        ), Document.class).into(new ArrayList<>());
    }
}
