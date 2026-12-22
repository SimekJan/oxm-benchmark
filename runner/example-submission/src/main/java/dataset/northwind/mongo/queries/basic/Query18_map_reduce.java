package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;

/**
 * Count products per supplier using MongoDB map-reduce.
 */
public class Query18_map_reduce implements MongoQuery<NoParams> {
    @Override
    public String id() {
        return "Q18";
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
        String mapFunction = "function() { emit(this.supplier_id, 1); }";
        String reduceFunction = "function(key, values) { return Array.sum(values); }";
        return context.getCollection("products")
            .mapReduce(mapFunction, reduceFunction, Document.class)
            .into(new ArrayList<>());
    }
}
