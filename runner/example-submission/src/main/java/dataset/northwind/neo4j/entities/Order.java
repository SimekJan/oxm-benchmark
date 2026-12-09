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

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Data
@NoArgsConstructor
@Node("Order")
public class Order {

    public Order(Long orderId, LocalDate orderDate) {
        this.orderId = orderId;
        this.orderDate = orderDate;
    }

    @Id
    @GeneratedValue
    private Long id;

    @Property("order_id")
    private Long orderId;

    @Property("order_date")
    private LocalDate orderDate;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Relationship(type = "orders_employee")
    private Employee employee;

    @Relationship(type = "orders_customer")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Customer customer;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Relationship(type = "order_product_relationships")
    private Set<Product> products = new HashSet<>();

    public void addProduct(Product p) {
        if (products.add(p)) {
            p.addOrder(this);
        }
    }
}
