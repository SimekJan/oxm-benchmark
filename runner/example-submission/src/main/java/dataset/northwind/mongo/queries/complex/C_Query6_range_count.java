package dataset.northwind.mongo.queries.complex;

import com.mongodb.client.MongoCollection;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import dataset.northwind.params.CQ6_Params;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Count products in a price range per category.
 */
public class C_Query6_range_count implements MongoQuery<CQ6_Params> {

    @Override
    public String id() {
        return "CQ6";
    }

    @Override
    public Class<CQ6_Params> parameterType() {
        return CQ6_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(MongoTemplate context, CQ6_Params params) {
        MongoCollection<Document> products = context.getCollection("products");
        return products.aggregate(List.of(
            new Document("$match", new Document("unit_price", new Document("$gte", params.unitPriceFrom().doubleValue())
                .append("$lte", params.unitPriceTo().doubleValue()))),
            new Document("$group", new Document("_id", "$category").append("productCount", new Document("$sum", 1))),
            new Document("$project", new Document("_id", 0).append("category", "$_id").append("productCount", 1))
        ), Document.class).into(new ArrayList<>());
    }
}
