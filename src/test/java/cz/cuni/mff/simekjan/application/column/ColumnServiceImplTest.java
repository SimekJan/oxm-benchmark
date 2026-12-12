package cz.cuni.mff.simekjan.application.column;

import com.fasterxml.jackson.databind.ObjectMapper;
import cz.cuni.mff.simekjan.application.column.mapper.ColumnMapper;
import cz.cuni.mff.simekjan.application.operation.OperationService;
import cz.cuni.mff.simekjan.application.relationship.RelationshipService;
import cz.cuni.mff.simekjan.application.table.TableEntity;
import cz.cuni.mff.simekjan.model.ColumnDatatype;
import cz.cuni.mff.simekjan.model.DatasetSchemaTablesInnerColumnsInner;
import cz.cuni.mff.simekjan.model.FunctionDistribution;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ColumnServiceImplTest {

    private final ColumnRepository repository = mock(ColumnRepository.class);
    private final ColumnServiceImpl service = new ColumnServiceImpl(
        repository, mock(ColumnMapper.class), mock(OperationService.class), mock(RelationshipService.class)
    );

    @Test
    void createsColumnWithAllValueSettingsFromJson() throws Exception {
        DatasetSchemaTablesInnerColumnsInner schema = new ObjectMapper().readValue("""
            {
              "name": "code",
              "datatype": "string",
              "numberOfUniqueValues": 12,
              "indexed": true,
              "uniqueValues": true,
              "partOfKey": true,
              "optional": true,
              "valueDistribution": [{"value": "A", "count": 4}, {"value": "B", "count": 8}],
              "distribution": "normal",
              "regexPattern": "[A-Z]+"
            }
            """, DatasetSchemaTablesInnerColumnsInner.class);
        when(repository.save(any(ColumnEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        TableEntity table = new TableEntity();

        service.createColumn(table, schema);

        ColumnEntity column = table.getColumns().getFirst();
        assertNotNull(column.getId());
        assertSame(table, column.getTable());
        assertEquals("code", column.getName());
        assertEquals(ColumnDatatype.STRING, column.getDatatype());
        assertEquals(12, column.getNumberOfUniqueValues());
        assertTrue(column.isIndexed());
        assertTrue(column.isUniqueValues());
        assertTrue(column.isPartOfKey());
        assertTrue(column.isOptional());
        assertEquals(Map.of("A", 4, "B", 8), column.getValueDistribution());
        assertEquals(FunctionDistribution.NORMAL, column.getDistribution());
        assertEquals("[A-Z]+", column.getRegexPattern());
        verify(repository).save(column);
    }

    @Test
    void preservesDefaultsWhenOptionalSettingsAreOmitted() throws Exception {
        DatasetSchemaTablesInnerColumnsInner schema = new ObjectMapper().readValue(
            "{\"name\":\"id\",\"datatype\":\"integer\"}", DatasetSchemaTablesInnerColumnsInner.class
        );
        when(repository.save(any(ColumnEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        TableEntity table = new TableEntity();

        service.createColumn(table, schema);

        ColumnEntity column = table.getColumns().getFirst();
        assertEquals(0, column.getNumberOfUniqueValues());
        assertFalse(column.isIndexed());
        assertFalse(column.isUniqueValues());
        assertFalse(column.isPartOfKey());
        assertFalse(column.isOptional());
        assertTrue(column.getValueDistribution().isEmpty());
        assertNull(column.getDistribution());
        assertNull(column.getRegexPattern());
    }
}
