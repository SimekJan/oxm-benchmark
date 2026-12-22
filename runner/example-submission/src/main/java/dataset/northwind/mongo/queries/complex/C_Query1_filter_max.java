package dataset.northwind.mongo.queries.complex;

import com.mongodb.client.MongoCollection;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import dataset.northwind.params.CQ1_Params;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Max price of products with a matching name prefix per category.
 */
public class C_Query1_filter_max implements MongoQuery<CQ1_Params> {

    @Override
    public String id() {
        return "CQ1";
    }

    @Override
    public Class<CQ1_Params> parameterType() {
        return CQ1_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(MongoTemplate context, CQ1_Params params) {
        MongoCollection<Document> products = context.getCollection("products");
        return products.aggregate(List.of(
            new Document("$match", new Document("product_name",
                new Document("$regex", "^" + params.productNameStartingLetter()))),
            new Document("$group", new Document("_id", "$category")
                .append("maxUnitPrice", new Document("$max", "$unit_price")))
        ), Document.class).into(new ArrayList<>());
    }
}
