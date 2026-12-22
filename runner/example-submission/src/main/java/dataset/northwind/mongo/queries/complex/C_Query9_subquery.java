package dataset.northwind.mongo.queries.complex;

import com.mongodb.client.MongoCollection;
import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Select products priced at or below the average product price.
 */
public class C_Query9_subquery implements MongoQuery<NoParams> {

    @Override
    public String id() {
        return "CQ9";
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
        MongoCollection<Document> products = context.getCollection("products");
        return products.aggregate(List.of(
            new Document("$group", new Document("_id", null).append("avgPrice", new Document("$avg", "$unit_price"))),
            new Document("$lookup", new Document("from", "products")
                .append("pipeline", List.of(new Document("$match", new Document())))
                .append("as", "products")),
            new Document("$unwind", "$products"),
            new Document("$match", new Document("$expr", new Document("$lte", List.of("$products.unit_price", "$avgPrice")))),
            new Document("$project", new Document("_id", 0).append("productName", "$products.product_name"))
        ), Document.class).into(new ArrayList<>());
    }
}
