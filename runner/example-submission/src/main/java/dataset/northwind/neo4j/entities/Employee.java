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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@Node("Employee")
public class Employee {

    public Employee(Long employeeId, String firstName, String lastName, LocalDate birthDate, LocalDate hireDate, String city) {
        this.employeeId = employeeId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.birthDate = birthDate;
        this.hireDate = hireDate;
        this.city = city;
    }

    @Id
    @GeneratedValue
    private Long id;

    @Property("employee_id")
    private Long employeeId;

    @Property("first_name")
    private String firstName;

    @Property("last_name")
    private String lastName;

    @Property("birth_date")
    private LocalDate birthDate;

    @Property("hire_date")
    private LocalDate hireDate;

    private String city;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Relationship(type = "employee_reports_to")
    private Employee reportsTo;

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ReadOnlyProperty
    @Relationship(type = "employee_reports_to", direction = Relationship.Direction.INCOMING)
    private List<Employee> subordinates = new ArrayList<>();

    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @ReadOnlyProperty
    @Relationship(type = "orders_employee", direction = Relationship.Direction.INCOMING)
    private List<Order> orders = new ArrayList<>();

    public void addSubordinate(Employee employee) {
        subordinates.add(employee);
        employee.setReportsTo(this);
    }

    public void addOrder(Order o) {
        orders.add(o);
        o.setEmployee(this);
    }
}