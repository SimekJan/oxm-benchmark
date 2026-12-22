package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.mongodb.client.model.Accumulators.sum;
import static com.mongodb.client.model.Aggregates.group;

/**
 * Count employees per city.
 */
public class Query05_count implements MongoQuery<NoParams> {
    @Override
    public String id() {
        return "Q5";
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
        return context.getCollection("employees")
            .aggregate(List.of(group("$city", sum("count", 1))), Document.class)
            .into(new ArrayList<>());
    }
}
