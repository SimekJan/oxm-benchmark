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
@Node("Product")
public class Product {

    public Product(Long productId, String name, Double unitPrice, String category) {
        this.productId = productId;
        this.productName = name;
        this.unitPrice = unitPrice;
        this.category = category;
    }

    @Id
    @GeneratedValue
    private Long id;

    @Property("product_id")
    private Long productId;

    @Property("product_name")
    private String productName;

    @Property("unit_price")
    private Double unitPrice;

    private String category;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Relationship(type = "product_supplier")
    private Supplier supplier;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ReadOnlyProperty
    @Relationship(type = "order_product_relationships", direction = Relationship.Direction.INCOMING)
    private Set<Order> orders = new HashSet<>();

    public void addOrder(Order o) {
        orders.add(o);
    }
}
