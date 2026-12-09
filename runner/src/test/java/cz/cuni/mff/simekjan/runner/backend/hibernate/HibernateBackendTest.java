package cz.cuni.mff.simekjan.runner.backend.hibernate;

import org.hibernate.HibernateException;
import org.hibernate.Session;
import org.junit.jupiter.api.Test;
import dataset.northwind.hibernate.entities.Customer;
import dataset.northwind.hibernate.entities.CustomerDetail;
import dataset.northwind.hibernate.entities.Employee;
import dataset.northwind.hibernate.entities.Order;
import dataset.northwind.hibernate.entities.Product;
import dataset.northwind.hibernate.entities.Supplier;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HibernateBackendTest {

    @Test
    void createsSessionForMappedEntities() throws SQLException {
        String url = "jdbc:mock:hibernate";
        var driver = mock(Driver.class);
        var connection = mock(Connection.class);
        var metadata = mock(DatabaseMetaData.class);
        var statement = mock(Statement.class);
        var preparedStatement = mock(PreparedStatement.class);
        when(driver.acceptsURL(url)).thenReturn(true);
        when(driver.connect(eq(url), any())).thenReturn(connection);
        when(connection.getMetaData()).thenReturn(metadata);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery(any())).thenReturn(mock(ResultSet.class));
        when(connection.prepareStatement(any(String.class))).thenReturn(preparedStatement);
        when(preparedStatement.executeQuery()).thenReturn(mock(ResultSet.class));
        when(metadata.getConnection()).thenReturn(connection);
        when(metadata.getDatabaseProductName()).thenReturn("PostgreSQL");
        when(metadata.getDatabaseProductVersion()).thenReturn("16.0");
        when(metadata.getDatabaseMajorVersion()).thenReturn(16);
        when(metadata.getDriverName()).thenReturn("mock");
        when(metadata.getSQLKeywords()).thenReturn("");
        DriverManager.registerDriver(driver);
        try {
            try (var factory = new HibernateBackend().createContextFactory(
                Map.of("connection", url),
                List.of(Customer.class, CustomerDetail.class, Employee.class, Order.class, Product.class, Supplier.class));
                 var context = factory.open()) {
                var session = assertInstanceOf(Session.class, context.value());
                assertNotNull(session.getSessionFactory().getMetamodel().entity(Supplier.class));
            }
        } finally {
            DriverManager.deregisterDriver(driver);
        }
    }

    @Test
    void rejectsInvalidConnectionSettings() {
        assertThrows(HibernateException.class, () -> new HibernateBackend().createContextFactory(
            Map.of("connection", "invalid-jdbc-url"), List.of()));
    }
}
