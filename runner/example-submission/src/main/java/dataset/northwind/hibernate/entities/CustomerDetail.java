package dataset.northwind.hibernate.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@Entity(name = "CustomerDetail")
@Table(name = "customers_details",
    indexes = {
        @Index(name = "idx_customer_id", columnList = "customer_id")
    })
public class CustomerDetail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", unique = true, nullable = false, length = 5)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", referencedColumnName = "customer_id")
    private Customer customer;

    @Column(name = "zip_code", length = 5)
    private String zipCode;

    @Column(name = "street_name", length = 26)
    private String streetName;

    @Column(name = "street_number", length = 5)
    private String streetNumber;

    @Column(name = "currency")
    private String currency;

    @Column(name = "company_code")
    private String companyCode;

    @Column(name = "status")
    private String status;
}
