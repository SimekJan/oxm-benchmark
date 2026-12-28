# Column value generation: working design

> **Status:** Proposal for discussion, not current behavior. This temporary
> design covers column values, keys, and relationships. Dataset-wide
> uniqueness is a future extension. See
> [column generation options](COLUMN_VALUE_GENERATION.md) for the draft
> strategy concepts.

## Main idea

The user describes the data a column should contain through its settings. The
system determines the appropriate strategy or supported combination; it does
not ask the user to select an implementation or save a separate strategy choice.
The settings remain the source of truth.

Strategy selection is **deterministic**, not a search for the "best" strategy.
Unknown, contradictory, ambiguous, or unsupported settings produce an error
instead of an arbitrary choice or a silent fallback.

## Responsibilities

- **Column definition:** holds the complete user-supplied settings. Its
  `check` validates the definition as a whole, including cross-setting
  consistency.
- **Strategy:** implements a common interface for one generation capability.
  It declares the settings that activate it and its role, checks compatibility
  with the column and context, and prepares generation.
- **Composition rule:** defines when capabilities can work together, their
  ordering, and the meaning and guarantees of the combination. Rules are
  registered separately from strategies.
- **Resolver:** maps settings to registered capabilities and applies
  composition rules to produce a generation plan. It does not contain a
  hard-coded list of strategies or combinations.
- **Capability API:** exposes registered capabilities, their settings,
  constraints, and supported combinations so the frontend can present them.

Adding a strategy should not require modifying the resolver or existing
strategies. It can use an existing generic composition rule when its contracts
fit; genuinely new combination semantics require a new rule. Combinations are
not automatically valid merely because their strategies exist.

## From settings to values

```mermaid
flowchart TD
    User["User configures column settings"] --> Check["Check complete column definition"]
    Check --> Resolve["Resolve requested capabilities"]
    Capabilities["Registered strategies"] --> Resolve
    Rules["Registered composition rules"] --> Resolve
    Resolve --> Validate["Check selected strategies and composition"]
    Validate -->|"Invalid, unsupported, or ambiguous"| Error["Report configuration error"]
    Validate -->|"Valid update"| Save["Persist column settings atomically"]
    Save --> Generate["On generation: resolve and validate again"]
    Generate --> Plan["Prepare column generation plan"]
    Plan --> Values["Generate values across row batches"]
    Capabilities --> API["Discoverable capability API"]
    Rules --> API
    API --> User
```

During an update, validate the complete candidate definition before saving it.
At generation time, resolve and validate again using the available generation
context, including row count, then prepare the plan before scheduling batches.
Checks requiring context not yet available at update time must be completed
before generation begins.

The column check and strategy checks have different purposes: the column
check handles the definition as a whole; each selected strategy checks its own
settings and compatibility. A setting that does not request a capability is
different from an invalid setting that does.

## Examples

- No distribution settings: use the default strategy. A regex is a column
  constraint, so a default string generator must still satisfy it.
- A function distribution: resolve the function strategy and check that it
  supports the column's datatype and settings.
- Exact counts plus a baseline: reserve the specified counts and use the
  baseline for remaining rows. The baseline must not violate exact counts,
  including zero counts.
- Two sources without a defined composition: reject the combination. Likewise,
  if multiple rules apply without an unambiguous resolution, report an error.

When no baseline is configured, use the default strategy, including for any
outputs remaining after exact counts. Other combinations remain to be decided.
The preferred direction is to express the default as one of the three
baseline strategies with fixed, datatype-appropriate parameters, rather than a
separate generation algorithm. The strategy and parameters for each datatype
are still to be defined.

Whole-column guarantees, such as exact counts, must hold across all batches.
Prepared plans must support concurrent generation without changing those
guarantees or making results depend on worker scheduling.

## Distributions in the generation plan

The first iteration supports each of the following on its own and
`valueCountDistribution` combined with **any one** of the other three. This is
a proposed behavior, not a claim about the existing implementation.

| Distribution | Role in the plan |
|---|---|
| `functionDistribution` | A baseline that selects numeric or date values within configured bounds according to a function. |
| `discreteFunctionDistribution` | A baseline that creates a finite pool of values, then applies a function to positions in that pool. It is intended for all datatypes. |
| `valueCountDistribution` | An exact-count constraint: assign specified values to exactly the requested number of outputs, including excluding values with count zero. |
| `valueShareDistribution` | A baseline that selects specified values according to their configured shares. Whether shares are exact proportions or approximate probabilities remains open. |

```mermaid
flowchart TD
    Settings["Distribution settings and column or relationship context"] --> Resolve["Resolve baseline and optional exact counts"]
    Resolve --> Function["Function baseline"]
    Resolve --> Discrete["Discrete function baseline"]
    Resolve --> Share["Value-share baseline"]
    Resolve --> Default["Default baseline when none configured"]
    Resolve --> Counts["Optional exact-count constraint"]
    Function --> Plan["Prepare combined distribution plan"]
    Discrete --> Plan
    Share --> Plan
    Default --> Plan
    Counts --> Plan
    Plan --> Check["Check feasibility and assign exact counts"]
    Check --> Fixed["Reserved outputs: exact-count values"]
    Check --> Remaining["Remaining outputs: baseline, excluding counted values"]
    Fixed --> Output["Column values or relationship choices"]
    Remaining --> Output
```

Only the selected baseline participates in a particular plan. Without exact
counts, it supplies all outputs. With counts, the plan reserves the requested
number of outputs for each listed value and uses the selected baseline for
the remainder. If none is configured, the default strategy is the baseline.
The baseline must exclude **every** counted value, including
zero-count values, so it cannot change their final counts. Remaining baseline
choices follow its distribution over the eligible values; their distribution
in the complete output can differ from the original baseline.

For example, for 100 outputs, `valueCountDistribution` can require `A` exactly
20 times. The chosen function, discrete-function, or value-share baseline
generates the other 80 outputs without producing `A`. A zero count for `B`
likewise prevents the baseline from producing `B`. Reserved outputs and
baseline outputs are placed across the whole column or relationship plan, not
counted independently per worker.

### Placing exact counts across workers

For outputs without row-specific placement restrictions, prepare a shared,
deterministic placement plan over all `N` outputs:

1. Number outputs `0..N-1` and define a seeded permutation of that entire
   range. Each output has a unique permuted position.
2. In a stable order, reserve disjoint position ranges whose lengths equal the
   specified counts. Positions outside those ranges use the baseline.
3. Each worker calculates the permuted position for each of its assigned
   outputs. A reserved position yields its assigned value; otherwise the
   worker uses the baseline, excluding **all** explicitly counted values.

```mermaid
flowchart LR
    Output["Output row number"] --> Permute["Shared permutation of all output positions"]
    Permute --> Reserved{"Position reserved?"}
    Reserved -->|"Yes"| Exact["Emit assigned exact-count value"]
    Reserved -->|"No"| Baseline["Sample baseline excluding counted values"]
    Exact --> Result["Output value"]
    Baseline --> Result
```

For 100 outputs with `A: 20` and `B: 10`, reserve positions `0..19` for `A`
and `20..29` for `B`. The other 70 positions use the baseline without `A` or
`B`. Each position is assigned to exactly one output, so the combined result
has exactly 20 instances of `A` and 10 of `B`. A zero-count value reserves no
positions but remains excluded from the baseline.

Workers implicitly receive their share through their assigned output rows;
they do not need shared counters or per-worker quotas. All workers must use
the same complete plan, including output numbering, value ordering, seed, and
permutation version. Baseline random choices must also be derived from stable
output identities, rather than batch-local state. Each output is generated
once, making the result independent of worker scheduling and batch boundaries.

Relationship outputs may have row-specific restrictions, such as forbidden
self-links or duplicate pairs. The permutation and ranges alone do not ensure
those restrictions: the relationship planner must find a feasible assignment
that preserves both the exact counts and relationship rules, or reject the
configuration before output. It must not silently reduce counts.

This design proposes that shares in a count-plus-share composition govern the
**remaining** outputs after counted values are excluded, with the remaining
shares normalized. They do not automatically guarantee shares of the complete
output. If exact whole-output shares are required, their interaction with
counts must be defined and checked separately.

The resolver must reject a plan before output if counts exceed the number of
outputs, values violate datatype or column constraints, or a remainder exists
but the baseline has no eligible values with positive probability. Uniqueness
and relationship constraints must also hold: for example, a count greater
than one conflicts with a unique column or a one-to-one relationship. A
discrete pool or share baseline containing only excluded values cannot supply a
non-empty remainder.

For columns, distribution outputs are column values or positions mapped to
values. Explicit counted and shared values must be reconciled with the same
column value domain and constraints; the precise pool representation remains
open. For relationships, a distribution can instead operate on referenced row
choices or, separately, on link counts. Counted choices must identify eligible
referenced rows, and counts constrain the final choices after any ordering or
shuffle, not merely positions before it. For many-to-many, a link-count
distribution applies on the chosen side only; row selection on the opposite
side must still respect duplicate-pair and self-link rules. The precise
user-facing way to identify referenced rows is not yet specified.

## Column and relationship generation

The proposed generator prepares column and relationship plans before workers
start. Workers use the same plans to generate table rows and, for many-to-many
relationships, a separate relationship table.

```mermaid
flowchart TD
    Settings["Column and relationship settings"] --> Check["Validate definitions and feasibility"]
    Check --> ColumnPlan["Prepare column value plans"]
    Check --> RelPlan["Prepare relationship plans"]
    ColumnPlan --> Workers["Parallel workers"]
    RelPlan --> Workers
    Workers --> Tables["Generated tables"]
    Workers --> JoinTables["Many-to-many relationship tables"]
```

### Column values and unique keys

A column plan maps a row number to a position in the column's value pool, then
maps that position to a valid value. The position-to-value mapping is stable and
one-to-one: the same position always gives the same value, and different
positions give different values.

```mermaid
flowchart LR
    Row["Column row number"] --> Choose["Choose value position"]
    Choose --> Map["Deterministic position-to-value mapping"]
    Map --> Value["Generated value"]
```

For a unique column or ID, the plan must give every row a distinct position.
For a non-unique column, a distribution can choose the same position for
multiple rows. The mapping must have enough valid values for the datatype and
column constraints. Whether the configured number of unique values guarantees
that every pool value appears remains open.

### Relationships and foreign keys

A relationship plan selects a **referenced row**, not just a value from the
referenced column's pool: a pool value might not occur in any generated row.
It then uses the referenced column's complete row-to-value plan to obtain the
key, ensuring the foreign key is actually present in the referenced column.

```mermaid
flowchart LR
    Source["Source row"] --> Select["Baseline selects target position"]
    Select --> Order{"Ordering"}
    Order -->|"Ordered: default"| BaselineRow["Baseline referenced row"]
    Order -->|"Shuffled"| Permute["Shared deterministic permutation"]
    Permute --> BaselineRow
    BaselineRow --> Target["Planned referenced row"]
    Counts["Optional exact counts for final rows"] --> Target
    Target --> TargetPlan["Referenced column's value plan"]
    TargetPlan --> FK["Referenced key value"]
```

Ordered selection applies the distribution directly to referenced row
positions. Shuffled selection permutes the positions before looking up rows,
scattering which rows receive the distribution's emphasis. The user chooses
the mode; ordered is the default. When exact counts are configured, their
whole-relationship plan reserves the specified final rows and excludes those
rows from baseline choices after ordering.

For example, 100 employees can each have an ID produced by a deterministic
row-to-UUID mapping. For 70 employee details in a one-to-one relationship,
select 70 distinct employee rows, optionally using a permutation to scatter
them, then apply that same employee ID mapping. A many-to-one relationship may
select the same referenced row multiple times, using a configured distribution.

A many-to-many relationship similarly selects referenced rows and resolves
their keys, but writes key pairs to an extra relationship table. Link-count
constraints apply to **one side only**; link counts on the other side are
consequences, not separately guaranteed. Link-count distribution and
selection of the opposite rows are distinct settings. The user can configure
duplicate-pair and self-link rules, with sensible defaults to be decided.

```mermaid
flowchart TD
    Side["Row on the chosen side"] --> Degree["Link-count distribution plan"]
    Degree --> Choices["Select opposite-side rows"]
    Selection["Row-selection distribution plan"] --> Choices
    Choices --> Keys["Resolve both endpoints through their column plans"]
    Keys --> Pair["Write pair to relationship table"]
```

In particular, exact counts of selected opposite-side rows would impose
link-count constraints on that opposite side. They cannot be combined with
independently guaranteed link-count constraints on the chosen side in this
iteration: that would be a two-sided constraint. Reject such a configuration
rather than silently weakening either guarantee.

Before generation, checks must reject impossible requirements, such as more
distinct links than eligible targets, a required reference to an empty table,
or insufficient valid values for a unique column. Shared row ordering, seed,
mapping and permutation parameters, and algorithm versions must be consistent
across workers so results do not depend on batch scheduling.

## Extensibility and discovery

The capability API should describe settings in a form the frontend can render
and validate, while the backend remains authoritative for validation. A
generic form can support newly registered capabilities; a specialized
presentation may still require frontend work.

For new strategy-specific settings to be added without changing existing API
and persistence models, their configuration needs an extensible, validated
format. The current fixed column fields do not provide that by themselves.
The format, discovery contract, and migration from current fields are not yet
specified.

The existing implementation uses a static strategy list and requires exactly
one Boolean match; it does not implement this composition model. Existing
documentation and code also differ on some draft distributions, so neither
should be taken as proof that all five concepts are implemented.

## Open decisions

- What other combinations and ordering rules should be supported beyond the
  four first-iteration distributions and count overlays?
- What should capability descriptions and the extensible settings format
  contain for both frontend presentation and backend validation?
- Are value shares approximate probabilities or exact proportions, and how
  do they relate to exact counts?
- Which baseline strategy and fixed parameters provide the default for each
  datatype and relationship context?
- How should relationship settings identify specific referenced rows for
  explicit counts and shares?
- What do uniqueness and `numberOfUniqueValues` guarantee when strategies
  are combined? Does the configured number define a pool or guarantee that all
  values appear?
- What should the defaults be for duplicate pairs and self-links, and how
  should composite keys be handled?
