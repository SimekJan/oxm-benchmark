package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.mongodb.client.model.Aggregates.group;

/**
 * Find distinct customer cities.
 */
public class Query17_distinct implements MongoQuery<NoParams> {
    @Override
    public String id() {
        return "Q17";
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
        return context.getCollection("customers")
            .aggregate(List.of(group("$city")), Document.class)
            .into(new ArrayList<>());
    }
}
