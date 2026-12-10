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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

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
     * across all sets; list fields and tuple fields are paired by index.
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
            Map<String, JsonNode> fields = new LinkedHashMap<>();
            Integer parameterSetCount = null;
            for (var field : parameters.properties()) {
                String key = field.getKey();
                JsonNode values = field.getValue();
                if (isTupleKey(key)) {
                    List<String> names = parseTupleNames(key, queryId);
                    if (!values.isArray() || values.isEmpty()) {
                        throw new IllegalArgumentException("Tuple parameter '" + key + "' for query '"
                            + queryId + "' must contain at least one tuple");
                    }
                    var columns = new ArrayList<List<JsonNode>>(names.size());
                    for (int i = 0; i < names.size(); i++) {
                        columns.add(new ArrayList<>(values.size()));
                    }
                    for (JsonNode tuple : values) {
                        List<JsonNode> elements = parseTupleValues(tuple, key, queryId);
                        if (elements.size() != names.size()) {
                            throw new IllegalArgumentException("Tuple parameter '" + key + "' for query '"
                                + queryId + "' must have " + names.size() + " values per tuple");
                        }
                        for (int i = 0; i < elements.size(); i++) {
                            columns.get(i).add(elements.get(i));
                        }
                    }
                    for (int i = 0; i < names.size(); i++) {
                        var column = mapper.createArrayNode();
                        columns.get(i).forEach(column::add);
                        if (fields.putIfAbsent(names.get(i), column) != null) {
                            throw new IllegalArgumentException("Duplicate parameter field '" + names.get(i)
                                + "' for query '" + queryId + "'");
                        }
                    }
                    parameterSetCount = validateListLength(parameterSetCount, values.size(), key, queryId);
                } else {
                    if (fields.putIfAbsent(key, values) != null) {
                        throw new IllegalArgumentException("Duplicate parameter field '" + key
                            + "' for query '" + queryId + "'");
                    }
                    if (values.isArray()) {
                        if (values.isEmpty()) {
                            throw new IllegalArgumentException("Parameter list '" + key + "' for query '"
                                + queryId + "' must not be empty");
                        }
                        parameterSetCount = validateListLength(parameterSetCount, values.size(), key, queryId);
                    }
                }
            }
            if (parameterSetCount == null) {
                parameterSetCount = 1;
            }

            List<P> parameterSets = new ArrayList<>(parameterSetCount);
            for (int index = 0; index < parameterSetCount; index++) {
                var parameterSet = mapper.createObjectNode();
                for (var field : fields.entrySet()) {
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

    /**
     * Ensures all parameter lists for a query describe the same number of sets.
     */
    private static Integer validateListLength(Integer current, int length, String name, String queryId) {
        if (current != null && current != length) {
            throw new IllegalArgumentException("Parameter lists for query '" + queryId
                + "' must have the same length (including '" + name + "')");
        }
        return length;
    }

    /**
     * Identifies a parameter key that groups multiple field names as a tuple.
     */
    private static boolean isTupleKey(String key) {
        return key.startsWith("(") && key.endsWith(")");
    }

    /**
     * Extracts and validates the field names from a tuple parameter key.
     */
    private static List<String> parseTupleNames(String key, String queryId) {
        List<String> names = Stream.of(key.substring(1, key.length() - 1).split(",", -1))
            .map(String::trim)
            .toList();
        if (names.isEmpty() || names.stream().anyMatch(String::isEmpty)
            || names.stream().distinct().count() != names.size()) {
            throw new IllegalArgumentException("Invalid tuple parameter name '" + key + "' for query '" + queryId + "'");
        }
        return names;
    }

    /**
     * Reads one tuple's values, accepting YAML sequences or parenthesized scalar text.
     */
    private List<JsonNode> parseTupleValues(JsonNode tuple, String key, String queryId) throws IOException {
        if (tuple.isArray()) {
            List<JsonNode> elements = new ArrayList<>(tuple.size());
            tuple.forEach(value -> elements.add(value.deepCopy()));
            return elements;
        }
        if (!tuple.isTextual()) {
            throw new IllegalArgumentException("Values for tuple parameter '" + key
                + "' in query '" + queryId + "' must be parenthesized tuples");
        }

        String text = tuple.textValue().trim();
        if (!text.startsWith("(") || !text.endsWith(")")) {
            throw new IllegalArgumentException("Values for tuple parameter '" + key
                + "' in query '" + queryId + "' must be parenthesized tuples");
        }
        String[] parts = text.substring(1, text.length() - 1).split(",", -1);
        List<JsonNode> elements = new ArrayList<>(parts.length);
        for (String part : parts) {
            String scalar = part.trim();
            if (scalar.isEmpty()) {
                throw new IllegalArgumentException("Tuple values for '" + key + "' in query '"
                    + queryId + "' must not be empty");
            }
            JsonNode value = mapper.readTree(scalar);
            if (value == null || value.isContainerNode()) {
                throw new IllegalArgumentException("Tuple values for '" + key + "' in query '"
                    + queryId + "' must be scalar values");
            }
            elements.add(value);
        }
        return elements;
    }
}
