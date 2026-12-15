package dataset.northwind.neo4j.entities;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Property;
import org.springframework.data.neo4j.core.schema.Relationship;

@Data
@NoArgsConstructor
@Node("CustomerDetail")
public class CustomerDetail {

    @Id
    @GeneratedValue
    private Long id;

    @Relationship(type = "customer_customer_detail")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Customer customer;

    @Property("zip_code")
    private String zipCode;

    @Property("street_name")
    private String streetName;

    @Property("street_number")
    private String streetNumber;

    private String currency;

    @Property("company_code")
    private String companyCode;

    private String status;
}
