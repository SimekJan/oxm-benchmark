package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import dataset.northwind.mongo.entities.Product;
import dataset.northwind.params.Q4_Params;

/**
 * Get all products in price range (Range query).
 */
public class Query04_range_query_non_indexed implements MongoQuery<Q4_Params> {

    @Override
    public String id() {
        return "Q4";
    }

    @Override
    public Class<Q4_Params> parameterType() {
        return Q4_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(MongoTemplate context, Q4_Params params) {
        return context.find(Query.query(Criteria.where("unitPrice")
            .gte(params.unitPriceFrom().doubleValue()).lte(params.unitPriceTo().doubleValue())), Product.class);
    }
}
