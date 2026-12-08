# Runner architecture

The runner is a standalone application in this repository. It compiles Hibernate submission sources at startup,
executes queries against populated databases, and reports the results.

## Workflow

```mermaid
flowchart TB
    DB[("Populated databases")]
    SRC["Submitted<br/>Java sources"] 
    RUN(["Standalone runner"])
    PARAMS["params.yaml"]
    CONFIG["runner-config.yaml"]
    OUT["Result report"]
    SRC --> RUN
    CONFIG --> RUN
    PARAMS --> RUN
    RUN -->|execute queries| DB
    RUN --> OUT

    classDef inputs fill: #111111, stroke: #1d5bdf
    classDef runner fill: #111111, stroke: #11550f
    classDef outputs fill: #111111, stroke: #f86363

    class SRC,PARAMS,CONFIG inputs
    class RUN runner
    class DB,OUT outputs
```

The user exports data from the Spring Boot app, imports it into the target databases, then starts the runner. The runner does not import data or alter schemas. Comparable runs require equivalent data, schemas and query semantics across databases.

## Structure

```mermaid
flowchart TB
    subgraph USER["User submission"]
        SRC["Java source folder"]
        UQ["Query implementations"]
        ENT["@Entity classes"]
        SRC --- UQ
        SRC --- ENT
    end

    subgraph RUNNER["Runner"]
        CORE["Runner core"]
        REG["RegistrationRegistry"]
        HR["HibernateRegistration"]
        LOAD["HibernateSubmission"]
        HQ["HibernateQuery interface"]
        Q["Query interface"]
        SPI["Backend SPI"]
        H["Hibernate backend"]
        CTX["Hibernate session<br/>(query context)"]

        CORE --> REG --> HR --> LOAD
        Q -->|narrows| HQ
        CORE --> SPI
        SPI --> H
        H -.->|planned: creates| CTX
    end

    LOAD -->|compiles and discovers| SRC
    HQ -.->|fulfills| UQ
    CORE -.->|planned: invokes run| UQ
    CORE -.->|planned: supplies| CTX
    UQ -.->|planned: uses| CTX
    CTX -.->|planned: connects to| DB[("Database")]

    classDef inputs fill: #111111, stroke: #1d5bdf
    classDef runner fill: #111111, stroke: #11550f
    classDef outputs fill: #111111, stroke: #f86363

    class USER,PARAMS,CONFIG inputs
    class RUNNER runner
    class DB,OUT outputs
```

The runner has its own `runner/pom.xml` and Docker image. It is a single Maven project, independent of the Spring
Boot build. Its core loads configuration, creates JUnit cases from registered queries, and handles execution and
reporting through the generic `Query` and `Backend` interfaces. ORM-specific types belong to backend packages and
submissions. Registrations are selected from configuration by backend ID; adding a backend is a project update.

Each backend supplies its typed query API, ORM dependencies, context lifecycle, schema validation and
metrics where supported. The runner ships as one image and JVM with compatible dependency versions.

## Submission

The submission consists of Java sources compiled by the runner at startup. The default Hibernate example is in:

```text
runner/example-submission/src/main/java/
```

Set `runner.sourceDir` to use another source root. Paths under that root must match the Java packages, all of which
must begin with `queries` (for example `queries/sales/Orders.java` declares `queries.sales.Orders`). Each concrete
query implements `HibernateQuery`, `MongoQuery` or `Neo4jQuery` and has a public no-argument constructor; Hibernate
`@Entity`, MongoDB `@Document` and Neo4j `@Node` classes are discovered throughout the source tree. Helpers and parameter classes belong in the same tree.
The runner compiles all sources together with the application runtime classpath, including Lombok's explicitly
enabled processor, and loads them with a parent-first class loader. Submission class names must not collide with
application classes. A compilation failure rejects the submission with file and line diagnostics; per-class
discovery and constructor failures are reported independently. A JDK is required.

`hibernateQueryDir`, `mongoQueryDir` and `neo4jQueryDir` select discovery folders relative to the shared source root, defaulting to
that root. An empty or missing discovery folder selects no queries for that backend; configured database entries using it
are skipped. The benchmark still requires at least one query to run successfully.

`RegistrationRegistry` maps backend IDs to query registrations. The test factory selects a registration for each
configured `runner.databases` entry, in configuration order, and creates a separate test for each entry and query.
This supports multiple database entries in one sequential run without hardcoding them in the test factory.
Only configured entries are selected.

`BackendRegistry` resolves each configured backend independently of query registration. For Hibernate, the
discovered entity classes and resolved JDBC connection settings configure a session factory per database entry.
The runner closes each query session and closes the factories before releasing the submission class loader.

```java
public interface Query<C, P> {
    String id();
    Class<P> parameterType();
    Class<C> contextType();
    boolean isOrdered();
    Object run(C context, P params);
}
```

Queries have a public no-argument constructor and declare their ID, parameter type and result ordering. The same ID
represents the same logical query across backends, with matching ordering. The runner supplies and closes the context,
and queries return results for reporting and comparison.

### Parameters

`params.yaml` contains parameter values by query ID. The same values are used across backends:

```yaml
q1:
  employeeId: [42, 43]
```

Scalar values make one parameter set; list values are zipped by index, while scalar fields are shared across sets.
Lists must be non-empty and have equal lengths. The runner binds each set to the query's `parameterType()`.
Parameterless queries use `NoParams` and have no entry in `params.yaml`. Missing or invalid parameters, duplicate
submitted query IDs, and missing selected queries are errors. For record parameter types, every field must be present
and non-null; unknown fields, duplicate YAML keys, and incompatible types are rejected. The example submission
provides `runner/example-submission/params.yaml`.

## Configuration

The standalone runner uses its own `runner/runner-config.yaml`, separate from the root `oxm_config.yaml` used by the
generator. Its database entries contain independent connection settings, so they must point to databases
populated by the import scripts. Add only the entries to run; their order determines the execution order.

```yaml
runner:
  numberOfRuns: 20
  warmupRuns: 1
  queries: []                     # Empty selects all registered queries.
  paramsFile: ./runner/example-submission/params.yaml
  sourceDir: ./runner/example-submission/src/main/java
  hibernateQueryDir: queries/northwind/hibernate/queries
  mongoQueryDir: queries/northwind/mongo/queries
  neo4jQueryDir: queries/northwind/neo4j/queries
  timeoutMs: 30000
  outputDir: ./runner/out
  databases:
    - id: pg-hibernate
      database: postgres
      backend: hibernate
      connection:
        connection: jdbc:postgresql://localhost:5433/oxm_benchmark
        username: postgres
        password: ${PG_PASSWORD}
```

`databases` is required and must contain at least one entry with a unique ID, database name, backend ID, and
`connection` mapping containing a non-empty `connection` address. Other connection fields are backend-specific;
string values may reference environment variables as `${NAME}`. Undefined variables are errors. Never put credentials
in reports or logs.

All fields shown above except `sourceDir`, `hibernateQueryDir`, `mongoQueryDir`, and `neo4jQueryDir` are required; the default source root
is `runner/example-submission/src/main/java`. The `queries` list contains unique, non-empty IDs and limits execution
to matching query IDs across configured database entries; an empty list selects all registered queries. Each selected
ID must be registered by at least one configured database backend.
Other relative paths resolve from the runner's working directory, not the configuration file's directory. The provided
example paths assume the repository root as the working directory.

## Execution

The runner invokes each submitted query with a context created by the backend.

```mermaid
sequenceDiagram
    participant U as User
    participant R as Runner
    participant B as Backend
    participant D as Populated database
    U->>R: Start with runner-config.yaml and params.yaml
    R->>R: Load configuration and registered classes
    R->>B: Initialize with resolved connection settings
    B->>D: Connect and validate where supported
    loop Each selected query
        R->>B: Open context and bind parameters
        opt Warm-up enabled
            R->>B: Invoke query once
            R->>R: Discard warm-up result
        end
        loop numberOfRuns
            R->>B: Invoke query
            R->>R: Record duration and discard result
        end
        R->>B: Close context
    end
```

The runner creates a JUnit dynamic test for each parameter set of each discovered query/database entry, plus tests for
discovery failures. Failures are reported per set without preventing other sets from running. Each test runs
sequentially with a fresh context and its bound parameters; the backend manages the context rather than running the
submitted query itself.

Fresh contexts reduce context-level cache carry-over but do not clear database, operating-system or JIT caches. Backend timeouts may not stop arbitrary Java code. Schema validation and diagnostic metrics depend on backend capabilities.

## Results

The runner prints loaded query class names and a JUnit summary with failures to the console. At the end of execution,
it writes `timings.json` under `outputDir`, creating the directory if needed. The `measurements` array contains one
entry per database and query with successfully bound parameter sets. Each entry has `databaseId`, `database`, `backend`,
`queryId`, `queryClass`, and `parameterSets`; each parameter-set entry contains its `params` and `durationsNanos`,
an array of separate durations in repetition order. Warmups and measured repetitions run separately for each set.
Durations use a monotonic clock around the query's `run` method only; warmup, parameter loading, context creation and
cleanup are excluded. Completed durations are retained if another invocation fails; failed invocations have no
duration, and failures remain visible in the JUnit summary. An output write failure also fails the run. The file is
replaced on each run.

```json
{
  "measurements": [
    {
      "databaseId": "pg-hibernate",
      "database": "postgres",
      "backend": "hibernate",
      "queryId": "Q1",
      "queryClass": "queries.example.Query1",
      "parameterSets": [
        {
          "params": {"employeeId": 42},
          "durationsNanos": [15000, 12000]
        }
      ]
    }
  ]
}
```

Query return values are discarded; the runner does not currently compare or verify their correctness.

## Runtime

Mount the runner configuration, `params.yaml`, and the configured submission source directory read-only and provide a
writable output directory and temporary directory. The image uses a JDK to compile submission classes at startup.
Database volumes must retain the data imported before the runner starts. External databases need addresses reachable
from the runner container; the example's `localhost` address is for running on the host.

Submissions are **trusted code**: containers are not security sandboxes, and read-only ORM settings cannot prevent arbitrary code from writing. Use dedicated databases and least-privilege accounts where possible.
