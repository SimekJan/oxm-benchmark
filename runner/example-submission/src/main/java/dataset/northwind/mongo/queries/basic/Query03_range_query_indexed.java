package dataset.northwind.mongo.queries.basic;

import cz.cuni.mff.simekjan.runner.backend.mongodb.MongoQuery;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import dataset.northwind.mongo.entities.Employee;
import dataset.northwind.params.Q3_Params;

/**
 * Get all employees with employeeId (Range query).
 */
public class Query03_range_query_indexed implements MongoQuery<Q3_Params> {

    @Override
    public String id() {
        return "Q3";
    }

    @Override
    public Class<Q3_Params> parameterType() {
        return Q3_Params.class;
    }

    @Override
    public boolean isOrdered() {
        return false;
    }

    @Override
    public Object run(MongoTemplate context, Q3_Params params) {
        return context.find(Query.query(Criteria.where("employeeId")
            .gte(params.employeeIdFrom()).lte(params.employeeIdTo())), Employee.class);
    }
}
