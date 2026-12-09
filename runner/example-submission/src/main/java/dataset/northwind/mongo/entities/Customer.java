package dataset.northwind.mongo.entities;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

@Data
@NoArgsConstructor
@Document(collection = "customers")
public class Customer {

    public Customer(Long customerId, String companyName, String city) {
        this.customerId = customerId;
        this.companyName = companyName;
        this.city = city;
    }

    @Id
    private ObjectId id;

    @Field("id")
    private Long datasetId;

    @Indexed(name = "idx_customer_id")
    @Field("customer_id")
    private Long customerId;

    @Field("company_name")
    private String companyName;

    private String city;
}
