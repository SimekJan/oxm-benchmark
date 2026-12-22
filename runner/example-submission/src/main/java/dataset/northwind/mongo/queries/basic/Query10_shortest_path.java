package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import dataset.northwind.params.Q10_Params;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Find the depth of the shortest connection between two suppliers.
 */
public class Query10_shortest_path implements MongoQuery<Q10_Params> {
    @Override
    public String id() {
        return "Q10";
    }

    @Override
    public Class<Q10_Params> parameterType() {
        return Q10_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(MongoTemplate context, Q10_Params params) {
        return context.getCollection("suppliers").aggregate(List.of(
            new Document("$match", new Document("supplier_id", params.supplierIdFrom())),
            new Document("$graphLookup", new Document("from", "suppliers_relationships")
                .append("startWith", "$supplier_id")
                .append("connectFromField", "suppliers_to_supplier_id")
                .append("connectToField", "suppliers_from_supplier_id")
                .append("as", "reachable")
                .append("depthField", "depth")
                .append("maxDepth", 10)),
            new Document("$unwind", "$reachable"),
            new Document("$match", new Document("reachable.suppliers_to_supplier_id", params.supplierIdTo())),
            new Document("$sort", new Document("reachable.depth", 1)),
            new Document("$limit", 1),
            new Document("$lookup", new Document("from", "suppliers")
                .append("localField", "reachable.suppliers_to_supplier_id")
                .append("foreignField", "supplier_id")
                .append("as", "target")),
            new Document("$unwind", "$target"),
            new Document("$project", new Document("companyName", "$company_name")
                .append("target", "$target.company_name")
                .append("depth", "$reachable.depth"))
        ), Document.class).into(new ArrayList<>());
    }
}
