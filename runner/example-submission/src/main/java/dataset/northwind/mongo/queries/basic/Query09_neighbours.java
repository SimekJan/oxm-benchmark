package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Find supplier connections up to two edges away.
 */
public class Query09_neighbours implements MongoQuery<NoParams> {
    @Override
    public String id() {
        return "Q9";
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
            new Document("$graphLookup", new Document("from", "suppliers_relationships")
                .append("startWith", "$supplier_id")
                .append("connectFromField", "suppliers_to_supplier_id")
                .append("connectToField", "suppliers_from_supplier_id")
                .append("as", "path")
                .append("maxDepth", 1)
                .append("depthField", "depth")),
            new Document("$unwind", "$path"),
            new Document("$match", new Document("$expr", new Document("$ne",
                List.of("$supplier_id", "$path.suppliers_to_supplier_id")))),
            new Document("$lookup", new Document("from", "suppliers")
                .append("localField", "path.suppliers_to_supplier_id")
                .append("foreignField", "supplier_id")
                .append("as", "target")),
            new Document("$unwind", "$target"),
            new Document("$project", new Document("fromSupplier", "$company_name")
                .append("toSupplier", "$target.company_name")
                .append("depth", "$path.depth"))
        ), Document.class).into(new ArrayList<>());
    }
}
