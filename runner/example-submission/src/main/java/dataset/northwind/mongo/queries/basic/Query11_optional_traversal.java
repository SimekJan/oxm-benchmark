package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Get all suppliers and their outgoing connection count, including zero.
 */
public class Query11_optional_traversal implements MongoQuery<NoParams> {
    @Override
    public String id() {
        return "Q11";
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
        return context.getCollection("suppliers").aggregate(List.of(
            new Document("$lookup", new Document("from", "suppliers_relationships")
                .append("localField", "supplier_id")
                .append("foreignField", "suppliers_from_supplier_id")
                .append("as", "suppliers")),
            new Document("$addFields", new Document("supplierCount", new Document("$size", "$suppliers"))),
            new Document("$project", new Document("company_name", 1).append("supplierCount", 1))
        ), Document.class).into(new ArrayList<>());
    }
}
