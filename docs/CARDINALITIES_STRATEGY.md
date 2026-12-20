# Relationship generation and cardinalities

This document describes the generator's current behavior. Relationship endpoints are called `from` (source) and
`to` (target) in the dataset schema.

## Foreign-key relationships

`many-to-one`, `one-to-many`, and `one-to-one` are represented by a foreign
key column on the dependent side:

| Relationship type | Foreign-key column | Current assignment |
|---|---|---|
| `many-to-one` | `from` / source | Each source row selects a target row uniformly at random, with replacement. |
| `one-to-many` | `to` / target | Each target row selects a source row uniformly at random, with replacement. |
| `one-to-one` | `from` / source | Dependent row *i* references target row *i*. The dependent table cannot have more rows than the referenced table. |

The many-to-one and one-to-many assignments do not guarantee that every row
on the referenced side is used, or that each referenced row receives a
particular number of references. For one-to-one, the row-index mapping ensures
that dependent rows reference distinct target rows; target rows beyond the
dependent table's row count remain unreferenced. For a self-reference with
`allowSelfLinks: false`, self-links are excluded; the one-to-one mapping shifts
each row to the next row, wrapping at the end.

## Many-to-many relationships

A `many-to-many` relationship generates a separate relationship table with
source and target key columns. The current implementation selects up to three
distinct target rows per source row. The count is reduced when fewer than three
eligible targets exist. With `allowSelfLinks: false`, a self-relationship
excludes the source row from its eligible targets.

This is a fixed fan-out, not a configurable cardinality or distribution.
Targets are selected without replacement for each source row, but can be
selected again for other source rows. There is no limit on how many sources
may point to the same target.

### Planned relationship distributions

Relationship metadata already has distribution settings (`distribution` and
`valueShareDistribution`), and the relationship API can update them. The
generator does not currently apply these settings; the fixed fan-out above is
the current behavior.

The planned distribution strategy is to constrain the number of links on one
side of a many-to-many relationship: for example, specify how many targets each
source should link to, or instead specify how many sources should link to each
target. These are alternative one-sided constraints, not simultaneous
guarantees. Enforcing both endpoint degree distributions requires coordinating
edge assignments across the whole relationship (and respecting distinct-link
and self-link rules), which is substantially more complex than independently
generating each source's links. The planned scope therefore supports a
distribution on either the source or target side; the degrees on the other side
are consequences of the generated links and are not guaranteed to match a
separate distribution.

The intended relationship-distribution options will follow the same
distribution model used for column values (see
[Column values and generation options](COLUMN_VALUE_GENERATION.md)). Most
distribution types and options are expected to apply in the same way, though
some may differ where relationship cardinalities have different constraints
than scalar column values.

## Parallel generation

The generator plans batches for every table and many-to-many relationship,
then submits them together to the shared worker pool. A task does not wait for
another table's output: foreign keys are computed from the tables' row counts
and deterministic IDs, so relationship generation does not depend on files
being generated in a particular order.

```mermaid
flowchart LR
    SCHEMA["Dataset schema and row counts"] --> PLAN["Plan table and relationship batches"]
    PLAN --> POOL["Submit all batches to shared worker pool"]
    POOL --> TABLES["Generate table batches"]
    POOL --> LINKS["Generate many-to-many batches"]
    TABLES --> EXPORT["Export generated batches"]
    LINKS --> EXPORT
```

The current behavior above is implemented in
[`DatasetGenerator`](../src/main/java/cz/cuni/mff/simekjan/generator/DatasetGenerator.java);
the worker-pool scheduling is in
[`GeneratorWorkerPool`](../src/main/java/cz/cuni/mff/simekjan/generator/GeneratorWorkerPool.java).
