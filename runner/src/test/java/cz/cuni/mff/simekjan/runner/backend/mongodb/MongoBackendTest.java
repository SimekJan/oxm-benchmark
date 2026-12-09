package cz.cuni.mff.simekjan.runner.backend.mongodb;

import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import dataset.northwind.mongo.entities.Supplier;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MongoBackendTest {

    @Test
    void createsTemplateForMappedEntities() {
        try (var factory = new MongoBackend().createContextFactory(
            Map.of("connection", "mongodb://localhost:27017/northwind"), List.of(Supplier.class));
             var context = factory.open()) {
            assertInstanceOf(MongoTemplate.class, context.value());
        }
    }

    @Test
    void rejectsInvalidConnectionSettings() {
        assertThrows(IllegalArgumentException.class, () -> new MongoBackend().createContextFactory(
            Map.of("connection", "mongodb://localhost:27017"), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new MongoBackend().createContextFactory(
            Map.of("connection", "mongodb://localhost:27017/northwind", "username", "user"), List.of()));
    }
}
