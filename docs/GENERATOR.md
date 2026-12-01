# DatasetGenerator workflow

Vocabulary:
- DataBatch: A batch of data generated for a table.
- RowBatch: A range of rows for one table, such as 10,000 rows.
- IdGenerationHelper: Helper that returns deterministic IDs for the same input and run context.
- RunContext: Shared generation context for one run (for now: `runSeed` and relationship info).
- Relationship info: Relationship metadata used together with `runSeed` to keep ID generation stable.

## Architecture

- Each table is divided into row batches. All batches for all tables are submitted together to a shared worker pool and processed concurrently, up to the pool's capacity. Generation does not wait for one table or batch to finish before scheduling the others. The worker-pool implementation and sizing are not prescribed here.
- A deterministic ID helper is used during generation so multiple parts of the app can compute the same ID at the same time (including parallel execution), as long as they use the same context and method inputs.
- The helper method takes:
  - `tableName`
  - `columnName`
  - `tableSize`
- The helper also reads run-level context:
  - `runSeed`
  - relationship info

- Methods are called repeatedly to create the dataset:
  - table data are generated in row batches to avoid running out of memory
  - completed row batches make up the table's generated file
  - generation is complete when all table batches have finished

```mermaid
flowchart TD
    subgraph GENERATOR["DatasetGenerator"]
        GENERATE([".generate(dataset,<br/>format, runContext)"])
        PARTITION(["Partition every table<br/>into row batches"])
        SUBMIT(["Submit all table-batch<br/>tasks together"])
        GENERATE_BATCH(["Generate one table<br/>row batch"])

        GENERATE --> PARTITION
        PARTITION --> SUBMIT
    end

    subgraph WORKERS["Shared worker pool"]
        POOL["Run submitted tasks<br/>concurrently up to pool<br/>capacity"]
    end

    SUBMIT --> POOL
    POOL --> GENERATE_BATCH

    subgraph ID_HELPER["IdGenerator (deterministic)"]
        INIT_CTX([".initialize(runSeed,<br/>relationshipInfo)"])
        GET_ID([".getId(tableName,<br/>columnName,<br/>tableSize)"])

        INIT_CTX --> GET_ID
    end

    subgraph DATA_EXPORTER["DataExporter - Implementations"]
        WRITE([".write(filename, data)"])
    end

    GENERATE -->|"Provides run context"| INIT_CTX
    GENERATE_BATCH -->|"Requests deterministic IDs"| GET_ID
    GENERATE_BATCH -->|"Writes completed batch"| WRITE

    WRITE -->|"Writes table output"| FILE["Generated table file"]

    classDef generator fill: #111111, stroke: #2563EB
    classDef exporter fill: #111111, stroke: #25c01f
    classDef idhelper fill: #111111, stroke: #f59e0b, stroke-width: 1.5px

    class GENERATE,PARTITION,SUBMIT,GENERATE_BATCH,POOL generator
    class WRITE exporter
    class INIT_CTX,GET_ID idhelper
```