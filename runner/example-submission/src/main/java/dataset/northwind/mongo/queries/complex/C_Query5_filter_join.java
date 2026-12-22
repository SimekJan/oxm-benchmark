package dataset.northwind.mongo.queries.complex;

import com.mongodb.client.MongoCollection;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import dataset.northwind.params.CQ5_Params;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Join matching suppliers with their products.
 */
public class C_Query5_filter_join implements MongoQuery<CQ5_Params> {

    @Override
    public String id() {
        return "CQ5";
    }

    @Override
    public Class<CQ5_Params> parameterType() {
        return CQ5_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(MongoTemplate context, CQ5_Params params) {
        MongoCollection<Document> suppliers = context.getCollection("suppliers");
        return suppliers.aggregate(List.of(
            new Document("$match", new Document("city", new Document("$regex", "^" + params.supplierCityStartingLetter()))),
            new Document("$lookup", new Document("from", "products")
                .append("localField", "supplier_id").append("foreignField", "supplier_id").append("as", "products")),
            new Document("$unwind", "$products"),
            new Document("$match", new Document("products.category", params.productCategory())),
            new Document("$project", new Document("_id", 0)
                .append("product", "$products.product_name").append("company", "$company_name"))
        ), Document.class).into(new ArrayList<>());
    }
}
