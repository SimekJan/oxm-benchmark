package dataset.northwind.hibernate.entities;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Data
@NoArgsConstructor
@Entity(name = "Suppliers")
@Table(name = "suppliers",
    indexes = {
        @Index(name = "idx_supplier_id", columnList = "supplier_id")
    }
)
public class Supplier implements java.io.Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", unique = true, nullable = false)
    private Long id;

    @Column(name = "supplier_id")
    private Long supplierId;

    @Column(name = "company_name", nullable = false, length = 40)
    private String companyName;

    @Column(name = "city", length = 25)
    private String city;

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "supplier")
    private Set<Product> products = new HashSet<>();

    @ManyToMany
    @JoinTable(
        name = "suppliers_relationships",
        joinColumns = @JoinColumn(name = "suppliers_from_supplier_id", referencedColumnName = "supplier_id"),
        inverseJoinColumns = @JoinColumn(name = "suppliers_to_supplier_id", referencedColumnName = "supplier_id")
    )
    private Set<Supplier> suppliesTo = new HashSet<>();

    @ManyToMany(mappedBy = "suppliesTo")
    private Set<Supplier> suppliedBy = new HashSet<>();

    public Supplier(Long supplierId, String companyName, String city) {
        this.supplierId = supplierId;
        this.companyName = companyName;
        this.city = city;
    }

    public void addSuppliesTo(Supplier target) {
        this.suppliesTo.add(target);
        target.getSuppliedBy().add(this);
    }

    public void addProduct(Product product) {
        products.add(product);
        product.setSupplier(this);
    }
}
