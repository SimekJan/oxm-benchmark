package cz.cuni.mff.simekjan.runner.config;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import cz.cuni.mff.simekjan.runner.api.NoParams;
import cz.cuni.mff.simekjan.runner.api.Query;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads parameters for a query.
 */
public final class ParameterLoader {

    private final ObjectMapper mapper = YAMLMapper.builder(
        YAMLFactory.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
        .addModule(new JavaTimeModule())
        .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
        .enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES)
        .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
        .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
        .build();

    /**
     * Binds one or more parameter sets to the query's declared parameter type. Scalar fields are shared
     * across all sets; list fields are paired by index.
     *
     * @param paramsFile path to the parameter YAML
     * @param query      query whose parameters are loaded
     * @param <P>        query parameter type
     * @return bound parameter sets
     * @throws IllegalArgumentException if the file or parameters are invalid
     */
    public <P> List<P> loadAll(Path paramsFile, Query<?, P> query) {
        Class<P> parameterType = query.parameterType();
        if (parameterType == NoParams.class) {
            return List.of(parameterType.cast(new NoParams()));
        }

        String queryId = query.id();
        try (var input = Files.newInputStream(paramsFile)) {
            JsonNode root = mapper.readTree(input);
            if (root == null || !root.isObject()) {
                throw new IllegalArgumentException("Parameter file must contain a mapping of query IDs: " + paramsFile);
            }
            JsonNode parameters = root.get(queryId);
            if (parameters == null) {
                throw new IllegalArgumentException("Missing parameters for query '" + queryId + "' in " + paramsFile);
            }
            if (!parameters.isObject()) {
                throw new IllegalArgumentException("Parameters for query '" + queryId + "' must be a mapping in " + paramsFile);
            }
            Integer parameterSetCount = null;
            for (var field : parameters.properties()) {
                JsonNode values = field.getValue();
                if (values.isArray()) {
                    if (values.isEmpty()) {
                        throw new IllegalArgumentException("Parameter list '" + field.getKey() + "' for query '"
                            + queryId + "' must not be empty");
                    }
                    if (parameterSetCount != null && parameterSetCount != values.size()) {
                        throw new IllegalArgumentException("Parameter lists for query '" + queryId
                            + "' must have the same length");
                    }
                    parameterSetCount = values.size();
                }
            }
            if (parameterSetCount == null) {
                parameterSetCount = 1;
            }

            List<P> parameterSets = new ArrayList<>(parameterSetCount);
            for (int index = 0; index < parameterSetCount; index++) {
                var parameterSet = mapper.createObjectNode();
                for (var field : parameters.properties()) {
                    JsonNode value = field.getValue();
                    parameterSet.set(field.getKey(),
                        (value.isArray() ? value.get(index) : value).deepCopy());
                }
                parameterSets.add(mapper.treeToValue(parameterSet, parameterType));
            }
            return List.copyOf(parameterSets);
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot load parameters for query '" + queryId + "' from " + paramsFile, e);
        }
    }
}
