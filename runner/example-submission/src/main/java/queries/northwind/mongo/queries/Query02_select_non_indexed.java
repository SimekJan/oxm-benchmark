package queries.northwind.mongo.queries;

import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import queries.northwind.mongo.entities.Employee;
import queries.northwind.params.Q2_Params;

/**
 * Get employee by first_name. That is non-indexed column.
 */
public class Query02_select_non_indexed implements MongoQuery<Q2_Params> {

    @Override
    public String id() {
        return "Q2";
    }

    @Override
    public Class<Q2_Params> parameterType() {
        return Q2_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(MongoTemplate context, Q2_Params params) {
        return context.find(Query.query(Criteria.where("firstName").is(params.firstName())), Employee.class);
    }
}
