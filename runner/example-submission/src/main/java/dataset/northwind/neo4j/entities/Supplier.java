package dataset.northwind.neo4j.entities;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.annotation.ReadOnlyProperty;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Property;
import org.springframework.data.neo4j.core.schema.Relationship;

import java.util.HashSet;
import java.util.Set;

@Data
@NoArgsConstructor
@Node("Supplier")
public class Supplier {

    public Supplier(Long supplierId, String name, String city) {
        this.supplierId = supplierId;
        this.companyName = name;
        this.city = city;
    }

    @Id
    @GeneratedValue
    private Long id;

    @Property("supplier_id")
    private Long supplierId;

    @Property("company_name")
    private String companyName;

    private String city;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ReadOnlyProperty
    @Relationship(type = "product_supplier", direction = Relationship.Direction.INCOMING)
    private Set<Product> products = new HashSet<>();

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Relationship(type = "suppliers_relationships")
    private Set<Supplier> suppliesTo = new HashSet<>();

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ReadOnlyProperty
    @Relationship(type = "suppliers_relationships", direction = Relationship.Direction.INCOMING)
    private Set<Supplier> suppliedBy = new HashSet<>();

    public void addProduct(Product p) {
        if (products.add(p)) {
            p.setSupplier(this);
        }
    }

    public void addSuppliesTo(Supplier s) {
        if (suppliesTo.add(s)) {
            s.getSuppliedBy().add(this);
        }
    }
}
