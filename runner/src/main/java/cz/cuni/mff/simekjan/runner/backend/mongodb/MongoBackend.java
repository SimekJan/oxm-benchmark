package cz.cuni.mff.simekjan.runner.backend.mongodb;

import com.mongodb.ConnectionString;
import com.mongodb.client.MongoClients;
import cz.cuni.mff.simekjan.runner.spi.Backend;
import cz.cuni.mff.simekjan.runner.spi.ContextFactory;
import cz.cuni.mff.simekjan.runner.spi.QueryContext;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.SimpleMongoClientDatabaseFactory;
import org.springframework.data.mongodb.core.convert.DefaultDbRefResolver;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Spring Data MongoDB backend implementation.
 */
public class MongoBackend implements Backend {

    /**
     * {@inheritDoc}
     */
    @Override
    public String id() {
        return "springdata-mongodb";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ContextFactory createContextFactory(Map<String, String> connection, List<Class<?>> mappedClasses) {
        String uri = connection.get("connection");
        if (uri == null || uri.isBlank()) {
            throw new IllegalArgumentException("MongoDB connection address is required");
        }
        if (connection.containsKey("username") || connection.containsKey("password")) {
            throw new IllegalArgumentException("MongoDB credentials must be included in the connection URI");
        }
        var connectionString = new ConnectionString(uri);
        String database = connectionString.getDatabase();
        if (database == null || database.isBlank() || connectionString.getCollection() != null) {
            throw new IllegalArgumentException("MongoDB connection URI must specify a database, not a collection");
        }

        var client = MongoClients.create(connectionString);
        MongoTemplate template;
        try {
            var databaseFactory = new SimpleMongoClientDatabaseFactory(client, database);
            var conversions = new MongoCustomConversions(List.of());
            var mappingContext = new MongoMappingContext();
            mappingContext.setSimpleTypeHolder(conversions.getSimpleTypeHolder());
            mappingContext.setInitialEntitySet(Set.copyOf(mappedClasses));
            mappingContext.afterPropertiesSet();
            var converter = new MappingMongoConverter(new DefaultDbRefResolver(databaseFactory), mappingContext);
            converter.setCodecRegistryProvider(databaseFactory);
            converter.setCustomConversions(conversions);
            converter.afterPropertiesSet();
            template = new MongoTemplate(databaseFactory, converter);
        } catch (RuntimeException | Error failure) {
            try {
                client.close();
            } catch (RuntimeException | Error cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }

        return new ContextFactory() {
            @Override
            public QueryContext open() {
                return new QueryContext() {
                    @Override
                    public MongoTemplate value() {
                        return template;
                    }

                    @Override
                    public void close() {
                        // The template and client are shared and owned by the factory.
                    }
                };
            }

            @Override
            public void close() {
                client.close();
            }
        };
    }
}
