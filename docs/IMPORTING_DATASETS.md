# Importing datasets guide

- Prepared imports for the Northwind example are available for PostgreSQL, MongoDB, and Neo4j.

## Quick step-by-step guide for PostgreSQL import

1. Generate dataset into `/generatedData` (default)
2. Connect to the Postgres Docker image (or your local installation)
   - to connect to the Docker image use: 
    ```shell
    docker compose exec postgres psql -U postgres -d postgres
    ```
    Or change the provided username and database name to that specified in `oxm_config.yaml` file.
3. Create a tables for the benchmark:
   ```sql
   CREATE TABLE employees (
       id bigint PRIMARY KEY,
       employee_id bigint, 
       first_name text, 
       last_name text, 
       birth_date date, 
       hire_date date, 
       city text, 
       reports_to bigint
   );
   ```
4. Copy generated data into the table:
   ```sql
   COPY employees (id, employee_id, last_name, first_name, birth_date, hire_date, city, reports_to)
   FROM '/generatedData/csv/employees.csv'
   WITH (FORMAT csv, HEADER MATCH);
   ```
5. Repeat for all tables in dataset.
6. Add foreign key constraints, do not validate here:
   ```sql
   ALTER TABLE orders ADD CONSTRAINT orders_customers_fk
   FOREIGN KEY (customer_id) REFERENCES customers(id) NOT VALID;
   ```
7. Repeat for all foreign key constraints in dataset.
8. Optionally validate after. All generated data should be valid, so this should not fail:
   ```sql
   ALTER TABLE orders VALIDATE CONSTRAINT orders_customers_fk;
   ```
9. Create indexes for the tables, if needed.
    ```sql
    CREATE INDEX ON orders (order_id);
    ```

### Copy-paste command to use prepared SQL script

The prepared script creates and loads all eight example-submission tables from `./generatedData/csv`, then adds
foreign keys and indexes. Generate CSV files named after those tables, with headers matching the column lists in the
script. The PostgreSQL container mounts `./generatedData` read-only at `/generatedData`; start or recreate it with
`docker compose up -d postgres` after changing the mount. Server-side `COPY` requires files readable by PostgreSQL.

```shell
docker compose exec -T postgres psql -U postgres -d postgres \
  -v ON_ERROR_STOP=1 --single-transaction \
  < runner/example-submission/src/main/java/queries/northwind/hibernate/import/CreateTables.sql
```

To delete the eight example-submission tables and their data, run this against the same database used for import:

```shell
docker compose exec -T postgres psql -U postgres -d postgres \
  -v ON_ERROR_STOP=1 --single-transaction \
  < runner/example-submission/src/main/java/queries/northwind/hibernate/import/DropTables.sql
```

The script uses `CASCADE`, so dependent objects outside the listed tables, including foreign key constraints on other
tables, are also removed.

### Possible improvements to importing speed got PostgreSQL

```sql
-- Session-level, before the load
SET synchronous_commit = off;        -- biggest single win, safe for a load
SET maintenance_work_mem = '1GB';    -- for index builds afterwards
SET work_mem = '64MB';
SET max_wal_size = '8GB';            -- fewer checkpoints during load
SET wal_compression = on;            -- if CPU is not the bottleneck

CREATE UNLOGGED TABLE my_table (     -- no WAL at all for the heap
  id bigint, name text, amount numeric, created date
);

-- One transaction, one COPY, no indexes
BEGIN;
COPY my_table FROM '/data/big.csv' WITH (FORMAT csv, HEADER true);
CREATE INDEX ON my_table (created, id);   -- build once, at the end
ANALYZE my_table;
COMMIT;
```

## Importing the Northwind example into MongoDB

Generate the same CSV files used by the PostgreSQL import, then run these commands from the repository root:

```shell
docker compose up -d --wait mongo
bash runner/example-submission/src/main/java/queries/northwind/mongo/import/import.sh
```

Compose mounts `./generatedData` read-only in the MongoDB container, which runs `mongoimport` against the
`northwind` database. Each of the eight CSV files becomes a separate collection, including the two relationship
tables. IDs and references are BSON 64-bit integers, dates are BSON dates at midnight UTC, and prices are doubles.
Blank CSV fields are omitted. The script creates unique indexes for the primary keys and the same secondary
indexes as the PostgreSQL script; MongoDB does not enforce foreign keys.

The script refuses to run if any of these collections already exist. Imports are not transactional: if one fails,
some collections may already have been created. To remove **all eight** Northwind collections before retrying,
run the following command; other collections in the database are left untouched:

```shell
docker compose exec -T mongo mongosh --quiet northwind --eval '
  for (const name of ["employees", "customers", "customers_details", "suppliers", "products",
    "orders", "suppliers_relationships", "order_product_relationships"]) {
    db.getCollection(name).drop();
  }
'
```

## Importing the Northwind example into Neo4j

Generate the same eight CSV files used by the PostgreSQL import. Start or recreate Neo4j so the read-only
`generatedData` mount and import directory configuration are applied, then run:

```shell
docker compose up -d --wait neo4j
bash runner/example-submission/src/main/java/queries/northwind/neo4j/import/import.sh
```

The script imports into the default `neo4j` database using the credentials in `compose.yaml`. It creates
`Employee`, `Customer`, `CustomerDetail`, `Supplier`, `Product`,
and `Order` nodes. Their `id` properties are the numeric primary keys from the CSVs, distinct from
the business keys such as `customer_id`. Numeric foreign keys and both relationship CSVs refer to these
primary keys, matching the PostgreSQL foreign keys.

Relationships are stored as native graph edges with the names and directions in the Northwind schema:
`employee_reports_to`, `customer_customer_detail`, `product_supplier`, `orders_customer`, `orders_employee`,
`suppliers_relationships`, and `order_product_relationships`. For example, traverse products in an order with
`MATCH (o:Order)-[:order_product_relationships]->(p:Product) RETURN o, p`.
The import creates uniqueness constraints on the node IDs and indexes on the five business keys.

The script refuses to run when Northwind nodes already exist. It also fails on existing schema objects with
the same names, or on missing relationship endpoints. The load uses separate batched transactions, so a failed
import can leave nodes and schema objects behind. To remove the imported nodes and named indexes and constraints
before retrying, run:

```shell
docker compose exec -T neo4j cypher-shell -u neo4j -p oxm_password --fail-fast \
  < runner/example-submission/src/main/java/queries/northwind/neo4j/import/cleanup.cypher
```

Cleanup deletes **every node** with any of the six labels listed above, even if the node belongs to another dataset 
or has other labels. It also deletes
**all relationships attached to those nodes**, including relationships to other data. Use a dedicated database
or check for other data using these labels before running it. Other nodes and schema objects are left untouched.
Cleanup runs in batches and can be rerun after an interruption.

Cypher `LOAD CSV` is convenient for this online, example-sized import. For a very large initial load into a
new offline database, consider `neo4j-admin database import` instead; it requires data in its bulk-import
format and a different database lifecycle.
