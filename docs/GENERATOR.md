# DatasetGenerator workflow

Vocabulary:
- DataBatch: A batch of data generated for a table.
- RowBatch: A range of rows for one table, such as 10,000 rows.
- IdGenerator: Deterministic mapping from a table name and row number to that record's integer ID.
- ID image: The dense integer space partitioned into a disjoint range for each table.

## Architecture

- Each table is divided into row batches. All batches for all tables are submitted together to a shared worker pool and processed concurrently, up to the pool's capacity. Generation does not wait for one table or batch to finish before scheduling the others. The worker-pool implementation and sizing are not prescribed here.
- Every generator instance uses the same seed and ID configuration: per-table row counts, table order, and the versions of the hash and permutation algorithms. Matching inputs and versions ensure every instance computes the same IDs, including during parallel generation.
- The generator knows each table's entity count. It assigns each table a dedicated, non-overlapping range in the dense ID image, with range sizes matching the tables' row counts. The configured table order determines how these ranges are laid out.
- For a record, the ID generator takes:
  - `tableName`
  - `rowNumber`
- A seeded permutation uses the seed, table name, and row number to produce an integer within that table's assigned range. For each table, it must be a bijection from valid row numbers to that range, giving every record a distinct ID without collisions between tables. The precise hash/permutation algorithms and their version identifiers must be agreed on by all instances.

- Methods are called repeatedly to create the dataset:
  - table data are generated in row batches to avoid running out of memory
  - completed row batches make up the table's generated file
  - generation is complete when all table batches have finished

```mermaid
flowchart TD
    subgraph GENERATOR["DatasetGenerator"]
        GENERATE([".generate(dataset,<br/>format, seed,<br/>ID configuration)"])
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

    subgraph ID_HELPER["IdGenerator"]
        CONFIG["Shared seed + ID configuration:<br/>row counts, table order,<br/>hash/permutation versions"]
        RANGES["Assign each table a disjoint<br/>range in the dense ID image"]
        GET_ID([".getId(tableName,<br/>rowNumber)"])
        PERMUTE["Seeded permutation maps<br/>tableName + rowNumber into range"]

        CONFIG --> RANGES
        RANGES --> GET_ID
        GET_ID --> PERMUTE
        CONFIG --> PERMUTE
    end

    subgraph DATA_EXPORTER["DataExporter - Implementations"]
        WRITE([".write(filename, data)"])
    end

    GENERATE -->|"Provides shared seed and configuration"| CONFIG
    GENERATE_BATCH -->|"Requests deterministic IDs"| GET_ID
    GENERATE_BATCH -->|"Writes completed batch"| WRITE

    WRITE -->|"Writes table output"| FILE["Generated table file"]

    classDef generator fill: #111111, stroke: #2563EB
    classDef exporter fill: #111111, stroke: #25c01f
    classDef idhelper fill: #111111, stroke: #f59e0b, stroke-width: 1.5px

    class GENERATE,PARTITION,SUBMIT,GENERATE_BATCH,POOL generator
    class WRITE exporter
    class CONFIG,RANGES,GET_ID,PERMUTE idhelper
```