package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.mongodb.client.model.Aggregates.group;
import static com.mongodb.client.model.Aggregates.project;
import static com.mongodb.client.model.Projections.include;

/**
 * Find cities in either customers or suppliers.
 */
public class Query12_union implements MongoQuery<NoParams> {
    @Override
    public String id() {
        return "Q12";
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
            new Document("$unionWith", new Document("coll", "suppliers")),
            project(include("city")),
            group("$city")
        ), Document.class).into(new ArrayList<>());
    }
}
