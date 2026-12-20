# DatasetGenerator workflow

Vocabulary:
- DataBatch: A batch of data generated for a table.
- RowBatch: A range of rows for one table, such as 10,000 rows.
- IdGenerator: Deterministic mapping from a table name and row number to that record's integer ID.
- ID image: The dense integer space partitioned into a disjoint range for each table.

## Generation overview

The generator takes a dataset schema and row counts, generates each table in row
batches, and writes the completed data as CSV or JSON. It generates values from
the column datatype and configuration. Additional relationship configuration is used 
to generate relationships data.

## Architecture

- Each table is divided into row batches. All batches for all tables are submitted together to a shared worker pool and processed concurrently, up to the pool's capacity. Generation does not wait for one table or batch to finish before scheduling the others. The worker-pool implementation and sizing are not prescribed here.
- Every generator instance uses the same seed and ID configuration: per-table row counts, table-name ordering rule, and the versions of the hash and permutation algorithms. Matching inputs and versions ensure every instance computes the same IDs, including during parallel generation.
- The generator knows each table's entity count. It assigns each table a dedicated, non-overlapping range in the dense ID image, with range sizes matching the tables' row counts. Tables are ordered by exact name using Java's case-sensitive `String.compareTo` (UTF-16 code unit order) to lay out the ranges, independently of input order.
- For a record, the ID generator takes:
  - `tableName`
  - `rowNumber`
- A seeded permutation uses the seed, table name, and row number to produce an integer within that table's assigned range. For each table, it must be a bijection from valid row numbers to that range, giving every record a distinct ID without collisions between tables. The precise hash/permutation algorithms and their version identifiers must be agreed on by all instances.

- Methods are called repeatedly to create the dataset:
  - table data are generated in row batches to avoid running out of memory
  - completed row batches make up the table's generated file
  - generation is complete when all table batches have finished

## Value distributions

For the complete list of column properties, see
[Column values and generation options](COLUMN_VALUE_GENERATION.md).

### Explicit value count distribution

`valueCountDistribution` is an array of `{ "value": "...", "count": n }` pairs
for an ordinary column, rather than a sampling formula. Values are strings
parsed according to the column datatype (string, boolean, integer, float, or
ISO date); duplicate values are rejected. Counts are nonnegative integer
output counts with a positive total. A zero-count value is never selected.

The generator reserves the specified count for each value in the column and
places those values across the generated rows. The total count must not exceed
the number of rows; if it is smaller, the remaining rows use another configured
or default generation strategy. A configured string regex must match every
listed value. Updating the array replaces it; an empty array clears it.

Both `valueCountDistribution` and `functionDistribution` may be saved, but
generation rejects a column with both set. Neither is required; without either,
the default datatype generator is used. Numeric defaults use uniform sampling:
integers range from 0 to 999,999 inclusive, and floats from 0 inclusive to
1,000 exclusive.  Value distributions are not supported for key or foreign-key 
generation, or for relationships.

### Function distribution

A function distribution defines a fixed sampling formula; it does not accept a
custom curve or parameters beyond `min`, `max`, and `start`. The formulas first
produce a normalized sample `x` in `[0, 1]`, then map it to a value or discrete
index. In the formulas below, each `U`, `U1`, and
`U2` is an independent random value uniformly sampled from `[0, 1)`.

| Distribution | Normalized sample `x` |
|---|---|
| `uniform` and `general` | `U` |
| `normal` | `0.5 + sqrt(-2 * ln(1 - U1)) * cos(2 * pi * U2) / 6`; redraw if the result is outside `[0, 1]` |
| `exponential` | `-ln(1 - U * (1 - exp(-5))) / 5` |
| `logarithmic` | `(exp(U * ln(10)) - 1) / 9` |

The normal formula is a Box-Muller sample centered at `0.5` with standard
deviation `1/6`, rejected and resampled outside `[0, 1]`. The exponential and
logarithmic formulas both concentrate samples near `min` by default. Setting
`start` to `max` replaces `x` with `1 - x` for those two distributions,
concentrating samples near `max`; `start` does not affect the other
distributions. If omitted, `start` defaults to `min`.

`min` and `max` are JSON strings parsed according to the column datatype;
numeric bounds use strings such as `"5"` and `"100.5"`, not JSON numbers.
For integer columns, they are inclusive integral numeric bounds. `uniform`
and `general` choose an integer uniformly from that range; the other
distributions map `x` to an integer offset with `floor(x * count)`, capped at
`count - 1`, where `count = max - min + 1`. For float columns, the mapped value
`min + x * (max - min)` is rounded to a representable float and kept within
the configured bounds. Dates use the integer sampling rule with inclusive
`min` and `max` specified as ISO-8601 dates (for example, `"1995-01-01"`).
Dates do not use `numberOfUniqueValues`.

String columns do not accept `min` or `max` and require a positive
`numberOfUniqueValues` when generation starts. The generator creates that many
distinct strings, using the configured regex or the default string generator,
then shuffles the pool and applies the integer sampling rule to its indices.
`start` selects the corresponding end of the shuffled pool for asymmetric
functions. The pool is shared across batches; its size is not a guarantee that
every value will appear in the generated rows. Generation fails if it cannot
build the pool.

For example, `docs/example/northwind-schema.json` configures the `unit_price`
column with a normal distribution between 5 and 100.


### ID generator implementation

`generator.IdGenerator` is a standalone, immutable helper. Construct it with a seed
and a list of `IdGenerator.Table` entries (exact table name and row count), in any
order, then call `getId(tableName, rowNumber)`.
Row numbers, per-table row counts, and IDs are non-negative `long` values. Row
numbers and IDs are zero-based, empty tables occupy no IDs, and the total row
count must not exceed `Long.MAX_VALUE` (IDs 0 through `Long.MAX_VALUE - 1`).

The current algorithm identifiers are `fnv1a64-splitmix64-v1` and
`affine-modulo-v1`, exposed as constants on `IdGenerator`. The hash is FNV-1a
over the UTF-8 table name, XORed with the seed and finalized with the SplitMix64
mixing function. For a table of size `n > 1`, the multiplier starts at
`floorMod(hash, n - 1) + 1` and advances cyclically until coprime to `n`;
the increment is `floorMod(mix(hash), n)`. The local ID is
`(multiplier * rowNumber + increment) mod n`. Singleton tables map to zero.
This permutation is deterministic, not cryptographically secure or a uniformly
random shuffle. Persist the seed, table configuration, ordering rule, and both
algorithm identifiers together whenever IDs must be reproduced across runs or
versions. Sorting by name changes range assignments from earlier input-order
implementations when their input was not already sorted.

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
        CONFIG["Shared seed + ID configuration:<br/>row counts, ordering rule,<br/>hash/permutation versions"]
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

- Note for future **unique values** expansion: A similar strategy to the one used in IdGenerator could be used to generate unique column values.
  - Each worker could be assigned a disjoint range of values for each column that requires uniqueness. This range would then go through an injective mapping function that produces a value for that column's data type.
  - Uniqueness inside each worker's range could be guaranteed by the injection, while uniqueness across workers would be guaranteed by the disjoint ranges.
  - An additional check may be needed to ensure that a given number of rows can be accommodated within the assigned range for each column, especially for columns with a limited set of unique values (e.g., string values with a specified regex).
  
- Note for future **valueCountDistribution** expansion:
  - An exact count can be split among workers by assigning each worker a disjoint range of rows and calculating (probably via random selection) how many of each value should be generated in that range based on the total counts. Each worker would then generate the specified number of each value within its assigned range, ensuring that the overall distribution matches the specified counts across all workers.
  - If a combined strategy (e.g., with `functionDistribution`) is used, workers would generate a random position for each value to be placed instead of the `functionDistribution` value. The function distribution would then be kept, because only random values would be replaced.