package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import dataset.northwind.mongo.entities.Employee;
import dataset.northwind.params.Q1_Params;

/**
 * Get employee with specific id. That is filter by indexed column.
 */
public class Query01_select_indexed implements MongoQuery<Q1_Params> {

    @Override
    public String id() {
        return "Q1";
    }

    @Override
    public Class<Q1_Params> parameterType() {
        return Q1_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(MongoTemplate context, Q1_Params params) {
        return context.findOne(Query.query(Criteria.where("employeeId").is(params.employeeId())), Employee.class);
    }
}
