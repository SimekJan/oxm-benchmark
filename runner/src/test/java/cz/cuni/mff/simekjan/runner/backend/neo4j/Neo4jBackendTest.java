package cz.cuni.mff.simekjan.runner.backend.neo4j;

import org.junit.jupiter.api.Test;
import org.springframework.data.neo4j.core.Neo4jTemplate;
import queries.northwind.neo4j.entities.Employee;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class Neo4jBackendTest {

    @Test
    void createsTemplateForMappedEntities() {
        try (var factory = new Neo4jBackend().createContextFactory(
            Map.of("connection", "bolt://localhost:7687"), List.of(Employee.class));
             var context = factory.open()) {
            assertInstanceOf(Neo4jTemplate.class, context.value());
        }
    }

    @Test
    void rejectsIncompleteCredentials() {
        assertThrows(IllegalArgumentException.class, () -> new Neo4jBackend().createContextFactory(
            Map.of("connection", "bolt://localhost:7687", "username", "neo4j"), List.of()));
    }
}
