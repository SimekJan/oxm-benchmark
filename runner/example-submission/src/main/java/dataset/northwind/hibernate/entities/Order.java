package dataset.northwind.hibernate.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Data
@NoArgsConstructor
@Entity(name = "Orders")
@Table(name = "orders",
    indexes = {
        @Index(name = "idx_order_id", columnList = "order_id")
    })
public class Order implements java.io.Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", unique = true, nullable = false)
    private Long id;

    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "order_date")
    private LocalDate orderDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", referencedColumnName = "employee_id")
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", referencedColumnName = "customer_id")
    private Customer customer;

    @ManyToMany
    @JoinTable(
        name = "order_product_relationships",
        joinColumns = @JoinColumn(name = "orders_order_id", referencedColumnName = "order_id"),
        inverseJoinColumns = @JoinColumn(name = "products_product_id", referencedColumnName = "product_id")
    )
    private Set<Product> products = new HashSet<>();

    public Order(Long orderId, LocalDate orderDate) {
        this.orderId = orderId;
        this.orderDate = orderDate;
    }

    public void addProduct(Product product) {
        products.add(product);
        product.getOrders().add(this);
    }
}
