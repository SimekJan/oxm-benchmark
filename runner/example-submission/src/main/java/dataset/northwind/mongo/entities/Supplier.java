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
@Document(collection = "suppliers")
public class Supplier {

    public Supplier(Long supplierId, String companyName, String city) {
        this.supplierId = supplierId;
        this.companyName = companyName;
        this.city = city;
    }

    @Id
    private ObjectId id;

    @Field("id")
    private Long datasetId;

    @Indexed(name = "idx_supplier_id")
    @Field("supplier_id")
    private Long supplierId;

    @Field("company_name")
    private String companyName;

    private String city;
}
