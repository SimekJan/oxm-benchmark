package cz.cuni.mff.simekjan.application.column;

import cz.cuni.mff.simekjan.model.ColumnFunctionDistribution;
import cz.cuni.mff.simekjan.model.UpdateTableColumnValuesCommand;
import cz.cuni.mff.simekjan.model.ValueShareDistributionInner;
import org.openapitools.jackson.nullable.JsonNullable;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonParser;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.module.SimpleModule;

import java.util.List;

@Configuration
public class ColumnUpdateJsonConfiguration {

    @Bean
    JsonMapperBuilderCustomizer columnUpdateJsonCustomizer() {
        SimpleModule module = new SimpleModule("column-update");
        module.setMixInAnnotation(UpdateTableColumnValuesCommand.class, ColumnUpdateMixin.class);
        return builder -> builder.addModule(module);
    }

    abstract static class ColumnUpdateMixin {
        @JsonDeserialize(using = DistributionDeserializer.class)
        abstract void setFunctionDistribution(JsonNullable<ColumnFunctionDistribution> value);

        @JsonDeserialize(using = ValueShareDistributionDeserializer.class)
        abstract void setValueShareDistribution(JsonNullable<List<ValueShareDistributionInner>> value);
    }

    public static class DistributionDeserializer extends ValueDeserializer<JsonNullable<ColumnFunctionDistribution>> {
        @Override
        public JsonNullable<ColumnFunctionDistribution> deserialize(JsonParser parser, DeserializationContext context) {
            return JsonNullable.of(context.readValue(parser, ColumnFunctionDistribution.class));
        }

        @Override
        public JsonNullable<ColumnFunctionDistribution> getNullValue(DeserializationContext context) {
            return JsonNullable.of(null);
        }
    }

    public static class ValueShareDistributionDeserializer extends ValueDeserializer<JsonNullable<List<ValueShareDistributionInner>>> {
        @Override
        public JsonNullable<List<ValueShareDistributionInner>> deserialize(JsonParser parser, DeserializationContext context) {
            return JsonNullable.of(context.readValue(parser, new TypeReference<List<ValueShareDistributionInner>>() {}));
        }

        @Override
        public JsonNullable<List<ValueShareDistributionInner>> getNullValue(DeserializationContext context) {
            return JsonNullable.of(null);
        }
    }
}
