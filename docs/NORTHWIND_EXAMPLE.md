# Northwind benchmark tutorial

This tutorial demonstrates how to run the whole process of generating a dataset, importing it into a PostgreSQL database, and running provided queries on it through Hibernate ORM. We include only fully supported features of the benchmark in time of preparing this tutorial.

Some Markdown viewers can run the commands in this tutorial directly from the editor. You can also run them in a terminal. Run the commands from the repository root so that the request body file paths resolve correctly.

## Northwind dataset schema

The diagram summarizes the tables and relationships in the [Northwind schema definition](example/northwind-schema.json).

```mermaid
classDiagram
    class Customer {
        +integer customer_id
        +string company_name
        +string city
    }
    class CustomerDetail {
        +integer customer_id
        +string zip_code
        +string street_name
        +string street_number
        +string currency
        +string company_code
        +string status
    }
    class Employee {
        +integer employee_id
        +string last_name
        +string first_name
        +date birth_date
        +date hire_date
        +string city
        +integer reports_to
    }
    class Order {
        +integer order_id
        +date order_date
        +integer employee_id
        +integer customer_id
    }
    class Product {
        +integer product_id
        +string product_name
        +float unit_price
        +integer supplier_id
        +string category
    }
    class Supplier {
        +integer supplier_id
        +string company_name
        +string city
    }

    Order "*" --> "0..1" Customer : Is placed by
    Order "*" --> "0..1" Employee : Is processed by
    Employee "*" --> "0..1" Employee : Reports to
    Supplier "0..1" <-- "*"  Product : Is produced by
    Order "*" <--> "*" Product : Is part of order
    Supplier "*" <--> "*" Supplier : Supplies to
    CustomerDetail "0..1" --> "1" Customer : Has details for

    style Employee fill: #111111, stroke: #1cc327
    style Order fill: #111111, stroke: #1cc327
    style Product fill: #111111, stroke: #1cc327
    style Supplier fill: #111111, stroke: #1cc327
    style Customer fill: #111111, stroke: #1cc327
    style CustomerDetail fill: #111111, stroke: #1cc327
```

## Prerequisites

- Docker and Docker Compose installed on your system.
- Java 25 and Maven installed on your system.
- `curl` and `jq` installed on your system.

### Starting the server

1) First you need to build the project and generate the API endpoints interfaces and model for data transfer in the API methods. To do this, run the following command in the root directory of the project:

```shell
mvn clean generate-sources
```

2) Then you can start the Spring Boot application by running the following command in the root directory of the project:

```shell
mvn spring-boot:run
```

This starts the Spring Boot application and makes the API available at `http://localhost:8080`.

### Uploading schema definition

3) With the server running, you can create the dataset by sending a POST request to the `/datasets` endpoint with the schema definition in the request body. You can use the following `curl` command to do this:

**-- Run the following command in a different terminal from the Spring Boot server. --**

```shell
DATASET_ID=$(curl -fsS -X POST http://localhost:8080/datasets \
  -H "Content-Type: application/json" \
  --data-binary @docs/example/northwind-schema.json | jq -er '.id')

echo "${DATASET_ID:?Dataset ID is missing}"
```

4) For this dataset, you can then upload queries in SQL format by sending a POST request to the `/datasets/{id}/querySets` endpoint with the queries in the request body. You can use the following `curl` command to do this:

**-- Run the following command and all subsequent curls in the same terminal session as the first one so that the captured IDs are available. --**

```shell
QUERY_SET_ID=$(curl -fsS -X POST "http://localhost:8080/datasets/${DATASET_ID:?Dataset ID is missing}/querySets" \
  -H "Content-Type: application/json" \
  --data-binary @docs/example/northwind-query-set.json | jq -er '.id')

echo "${QUERY_SET_ID:?Query set ID is missing}"
```

### Creating and adjusting the benchmark

5) Create a benchmark using the dataset and query set IDs. The response contains the benchmark ID, which is saved for the following steps.

```shell
BENCHMARK_BODY=$(jq -n \
  --arg name "Northwind benchmark" \
  --arg datasetId "${DATASET_ID:?Dataset ID is missing}" \
  --arg querySetId "${QUERY_SET_ID:?Query set ID is missing}" \
  '{name: $name, datasetId: $datasetId, querySetId: $querySetId}')

BENCHMARK_ID=$(curl -fsS -X POST http://localhost:8080/benchmarks \
  -H "Content-Type: application/json" \
  --data-binary "$BENCHMARK_BODY" | jq -er '.id')

echo "${BENCHMARK_ID:?Benchmark ID is missing}"
```

6) Retrieve the dataset's tables and save their names and IDs for later use.

```shell
TABLES=$(curl -fsS "http://localhost:8080/datasets/${DATASET_ID:?Dataset ID is missing}" \
  | jq -ec '.tables | if type == "array" then map({name, id}) else error("Missing tables array") end')

printf '%s\n' "${TABLES:?Tables are missing}" | jq .
```

7) Set the size of every table to 20 rows by sending a PUT request for each table ID.

```shell
TABLE_IDS=$(printf '%s\n' "${TABLES:?Tables are missing}" \
  | jq -er 'if length > 0 and all(.[]; (.id | type == "string" and length > 0))
            then .[].id else error("Tables or table IDs are missing") end')

printf '%s\n' "${TABLE_IDS:?Table IDs are missing}" | while IFS= read -r TABLE_ID; do
  curl -fsS -X PUT "http://localhost:8080/tables/$TABLE_ID" \
    -H "Content-Type: application/json" \
    --data-binary '{"size": 20}' || exit 1
  printf 'Updated table %s\n' "$TABLE_ID"
done
```

### Generating the dataset

8) Request generation of the benchmark dataset in CSV format.

```shell
curl -i -f -X POST "http://localhost:8080/benchmarks/${BENCHMARK_ID:?Benchmark ID is missing}/generate" \
  -H "Content-Type: application/json" \
  --data-binary '{"formats": ["CSV"]}'
```

The server returns HTTP 202 when it accepts the request.

### Importing the dataset into PostgreSQL

9) Start the PostgreSQL database using Docker Compose. The database is configured in `compose.yaml` and will be available at `localhost:5433` to not clash with your local instance if any. Run the following command to start the PostgreSQL container:

```shell
docker compose up -d postgres
```

10) Now run the following command to import the generated data into the PostgreSQL database. This command executes the SQL script that also creates the necessary tables in the `postgres` database. See [the import guide](IMPORTING_DATASETS.md) for batch-file requirements and the MongoDB and Neo4j imports.

```shell
docker compose exec -T postgres psql -U postgres -d postgres \
  -v ON_ERROR_STOP=1 --single-transaction \
  < runner/example-submission/src/main/java/dataset/northwind/hibernate/import/CreateTables.sql
```

### Running queries through Hibernate ORM

11) Build the standalone runner:

```shell
mvn -f runner/pom.xml package
```

12) Start the runner with the configuration file. The runner will connect to the `postgres` database and execute the queries defined in the example submission.

```shell
java -jar runner/target/oxm-benchmark-runner-1.0-SNAPSHOT.jar \
runner/runner-config.yaml
```

- Results are located in `runner/out/timings.json`.

## Cleaning up

Stop container with running PostgreSQL database:

```shell
docker compose down postgres
````

Following command removes all imported tables from the database. You can run it if you want to start over with a clean database.

```shell
docker compose exec -T postgres psql -U postgres -d postgres \
  -v ON_ERROR_STOP=1 --single-transaction \
  < runner/example-submission/src/main/java/dataset/northwind/hibernate/import/DropTables.sql
```

### Additional created files

- `/data/app.db` was created by the main app and can be removed if you want to start over.

- Dataset files are generated in `generatedData/csv`.

- Results are located in `runner/out/timings.json`.
