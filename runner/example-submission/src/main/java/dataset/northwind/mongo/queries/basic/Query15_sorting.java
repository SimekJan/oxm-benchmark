package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import dataset.northwind.mongo.entities.Product;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

/**
 * Sort products by non-indexed unit price.
 */
public class Query15_sorting implements MongoQuery<NoParams> {
    @Override
    public String id() {
        return "Q15";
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
        return context.find(new Query().with(Sort.by("unitPrice")), Product.class);
    }
}
