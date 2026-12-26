# Column value generation: working design

> **Status:** Proposal for discussion, not current behavior. This temporary
> design covers ordinary column values, not key or relationship generation.
> See [column generation options](COLUMN_VALUE_GENERATION.md) for the draft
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
- Exact counts plus a baseline: a composition rule **could** reserve the
  specified counts and use the baseline for remaining rows. It must ensure
  that baseline values do not violate exact counts, including zero counts.
- Two sources without a defined composition: reject the combination. Likewise,
  if multiple rules apply without an unambiguous resolution, report an error.

The default may also provide a missing baseline when a composition rule
explicitly permits it. The exact supported combinations remain to be decided.

Whole-column guarantees, such as exact counts, must hold across all batches.
Prepared plans must support concurrent generation without changing those
guarantees or making results depend on worker scheduling.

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

- Which combinations and ordering rules should be supported first?
- What should capability descriptions and the extensible settings format
  contain for both frontend presentation and backend validation?
- Are value shares approximate probabilities or exact proportions, and how
  do they relate to exact counts?
- When exact counts leave rows unassigned, should the default baseline be
  implicit or must the user configure a baseline?
- What do uniqueness and `numberOfUniqueValues` guarantee when strategies
  are combined?
