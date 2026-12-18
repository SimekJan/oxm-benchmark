# OXM-benchmark

As of now the benchmark is in an early stage of development and is not yet fully functional. The specific workings of the whole project were not yet fully decided. This Readme should reflect currently intended functionality and is not yet a complete documentation of the project. The project is still under development and the documentation will be updated as the project progresses.

Currently, a working minimal path through the benchmark is implemented and can be run. To see a full tutorial on how to run this minimal path on the provided example *Northwind* dataset, see the [docs/NORTHWIND_EXAMPLE.md](docs/NORTHWIND_EXAMPLE.md) file.

## Overview

The project consists of two parts:
  1) Spring Boot application that is used to analyze dataset definition, adjust parameters of the dataset and generate and export realistic data to files.
   2) Standalone runner that is used to run the benchmark on selected databases on a given dataset and queries. The runner is built independently and can be run without the Spring Boot application.

## Other useful documentation

**--- In various stages of completion. ---**

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) - describes top level architecture of the whole benchmark project and its components.
- [docs/FLOW.md](docs/FLOW.md) - also describes the whole benchmark but fucuses more on data used in each step and their flow through the benchmark.
- [docs/GENERATOR.md](docs/GENERATOR.md) - focuses more in detail in how the generator is implemented and how it works.
- [docs/COLUMN_VALUE_GENERATION.md](docs/COLUMN_VALUE_GENERATION.md) - lists the `ColumnEntity` properties related to column values and generation.
- [docs/IMPORTING_DATASETS.md](docs/IMPORTING_DATASETS.md) - describes the process of how to import the generated datasets into the DBs.  
- [docs/RUNNER_ARCHITECTURE.md](docs/RUNNER_ARCHITECTURE.md) - describes the architecture of the runner and how it works.


## Building the Spring Boot app

To build the project first you need to compile the generated source by running:

```bash
mvn clean generate-sources
```

in root directory. This will generate API endpoints interfaces to be implemented by the code and model for data transfer
in the API methods.

## Standalone runner

The standalone runner is built independently with `mvn -f runner/pom.xml package` and requires a JDK at runtime.
Submissions are compiled at startup from `runner.sourceDir` (default:
`runner/example-submission/src/main/java`); changing a submission does not require rebuilding the runner.

The submission contract:
1. Put each Java source under `sourceDir/`, with its path matching its package and class name.
2. Implement `HibernateQuery<P>`, `MongoQuery<P>` or `Neo4jQuery<P>`, including its ID, parameter type, ordering and `run` method.
3. Give every concrete query class a public no-argument constructor.
4. Put Hibernate `@Entity`, MongoDB `@Document`, Neo4j `@Node`, and any helper or parameter classes in the same source tree.
5. Use dependencies on the runner's runtime classpath; Lombok annotation processing is supported.

Compilation errors report their source files and line numbers. Each query's discovery or execution failure is reported
independently. Submissions are trusted Java code, not sandboxed.
`hibernateQueryDir`, `mongoQueryDir` and `neo4jQueryDir` select discovery folders relative to `sourceDir`; they default to the source root.
Entity discovery covers the entire source tree.
An empty or missing discovery folder skips queries for configured databases using that backend. At least one query must
run successfully for the benchmark to succeed.

In IntelliJ IDEA, link `runner/pom.xml` as a Maven project (right-click the file and select **Add as Maven Project**),
then reload Maven projects. This imports the runner's dependencies without combining the builds.

From the repository root, set `PG_PASSWORD` and run the packaged application with
`java -jar runner/target/oxm-benchmark-runner-1.0-SNAPSHOT.jar [runner-config.yaml]`.
The optional configuration path defaults to `CONFIG_FILE` or `runner/runner-config.yaml`. Paths inside the
configuration are relative to the working directory except the query discovery folders. The Hibernate backend creates a session factory using the
configured JDBC connection and discovered entities; the runner opens a session and executes each query.
The Neo4j backend uses the configured Bolt connection, optional username and password (both required if either is set),
and discovered `@Node` classes to create a Spring Data Neo4j template.
The MongoDB backend uses a MongoDB connection URI containing the database name and, if needed, credentials,
with discovered `@Document` classes to create a MongoDB template.
After the run, `runner.outputDir/timings.json` contains one entry per database and query, with separate nanosecond
durations for each parameter set and measured repetition. Warmup, parameter binding, and context creation and cleanup
are excluded. Results from successful invocations are retained even if another query fails.