package dataset.northwind.mongo.entities;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.DocumentReference;
import org.springframework.data.mongodb.core.mapping.Field;

@Data
@NoArgsConstructor
@Document(collection = "customers_details")
public class CustomerDetail {

    @Id
    private ObjectId id;

    @Indexed(name = "idx_customer_id")
    @Field("customer_id")
    @DocumentReference(lookup = "{ 'customer_id' : ?#{#target} }")
    private Customer customer;

    @Field("zip_code")
    private String zipCode;

    @Field("street_name")
    private String streetName;

    @Field("street_number")
    private String streetNumber;

    private String currency;

    @Field("company_code")
    private String companyCode;

    private String status;
}
