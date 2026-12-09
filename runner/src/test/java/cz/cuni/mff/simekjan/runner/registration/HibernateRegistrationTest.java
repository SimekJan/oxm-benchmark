package cz.cuni.mff.simekjan.runner.registration;

import cz.cuni.mff.simekjan.runner.backend.hibernate.HibernateRegistration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HibernateRegistrationTest {

    @TempDir
    Path directory;

    @Test
    void discoversExampleEntitiesAndQueries() throws IOException {
        Path example = Path.of("example-submission/src/main/java/dataset/northwind");
        Path relocated = directory.resolve("dataset/fixture");
        try (var sources = Files.walk(example)) {
            for (Path source : sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                Path target = relocated.resolve(example.relativize(source));
                Files.createDirectories(target.getParent());
                Files.writeString(target, Files.readString(source).replace("dataset.northwind", "dataset.fixture"));
            }
        }

        try (var registration = new HibernateRegistration(directory, Path.of("dataset/fixture/hibernate/queries"))) {
            var entities = registration.mappedClasses().stream().map(Class::getSimpleName).collect(Collectors.toSet());

            assertEquals(Set.of("Customer", "CustomerDetail", "Employee", "Order", "Product", "Supplier"), entities);
            assertTrue(registration.mappedClasses().stream()
                .allMatch(entity -> entity.getName().startsWith("dataset.fixture.hibernate.entities.")));
            assertEquals(18, registration.queries().size());
            assertEquals(0, registration.failures().size());
        }
    }
}
