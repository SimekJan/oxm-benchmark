package dataset.northwind.mongo.queries.complex;

import com.mongodb.client.MongoCollection;
import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import dataset.northwind.params.CQ7_Params;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Filter employees by name prefixes, city, birth date, and hire date.
 */
public class C_Query7_multi_filter implements MongoQuery<CQ7_Params> {

    @Override
    public String id() {
        return "CQ7";
    }

    @Override
    public Class<CQ7_Params> parameterType() {
        return CQ7_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(MongoTemplate context, CQ7_Params params) {
        MongoCollection<Document> employees = context.getCollection("employees");
        Date birthDate = Date.from(params.birthDate().atStartOfDay(ZoneOffset.UTC).toInstant());
        Date hireDate = Date.from(params.hireDate().atStartOfDay(ZoneOffset.UTC).toInstant());
        return employees.aggregate(List.of(
            new Document("$match", new Document("first_name", new Document("$regex", "^" + params.firstNameStartingLetter()))
                .append("last_name", new Document("$regex", "^" + params.lastNameStartingLetter()))
                .append("city", params.cityName()).append("birth_date", new Document("$lt", birthDate))
                .append("hire_date", new Document("$gt", hireDate))),
            new Document("$project", new Document("_id", 0).append("firstName", "$first_name").append("lastName", "$last_name"))
        ), Document.class).into(new ArrayList<>());
    }
}
