#!/usr/bin/env bash
set -euo pipefail

# List the required CSV tables and their expected headers.
tables=(
  'employees|employee_id,last_name,first_name,birth_date,hire_date,city,reports_to'
  'customers|customer_id,company_name,city'
  'customers_details|customer_id,zip_code,street_name,street_number,currency,company_code,status'
  'suppliers|supplier_id,company_name,city'
  'products|product_id,product_name,unit_price,supplier_id,category'
  'orders|order_id,order_date,employee_id,customer_id'
  'suppliers_relationships|suppliers_from_supplier_id,suppliers_to_supplier_id'
  'order_product_relationships|orders_order_id,products_product_id'
)

# Check that all CSV batches are present, readable, and have the expected headers.
shopt -s nullglob
for table in "${tables[@]}"; do
  IFS='|' read -r name expected_header <<< "$table"
  files=(./generatedData/csv/"${name}"_[0-9]*.csv)
  if (( ${#files[@]} == 0 )); then
    echo "No CSV batches found for $name" >&2
    exit 1
  fi
  for ((batch = 0; batch < ${#files[@]}; batch++)); do
    if [[ ! -f "./generatedData/csv/${name}_${batch}.csv" ]]; then
      echo "Missing batch $batch for $name" >&2
      exit 1
    fi
  done
  for file in "${files[@]}"; do
    [[ "${file##*/}" =~ ^${name}_[0-9]+\.csv$ && -r "$file" ]] || {
      echo "Invalid or unreadable batch: $file" >&2; exit 1;
    }
    IFS= read -r header < "$file" || { echo "Cannot read header from $file" >&2; exit 1; }
    if [[ "${header%$'\r'}" != "$expected_header" ]]; then
      echo "Unexpected header in $file: $header" >&2
      exit 1
    fi
  done
done

# Locate the import script and check that no Northwind nodes already exist.
script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
existing=$(docker compose exec -T neo4j cypher-shell -u neo4j -p oxm_password --format plain \
  'MATCH (n) WHERE any(label IN labels(n) WHERE label IN ["Employee", "Customer", "CustomerDetail", "Supplier", "Product", "Order", "NorthwindEmployee", "NorthwindCustomer", "NorthwindCustomerDetail", "NorthwindSupplier", "NorthwindProduct", "NorthwindOrder"]) RETURN count(n) AS existing;')
if [[ "$existing" != $'existing\n0' ]]; then
  echo "Cannot import: Northwind nodes already exist or preflight returned an unexpected result: $existing" >&2
  exit 1
fi

# Pass the batch file paths and import script to Neo4j's cypher-shell. Import the data themselves.
{
  for table in "${tables[@]}"; do
    IFS='|' read -r name expected_header <<< "$table"
    printf ':param %s => [' "$name"
    separator=''
    for file in ./generatedData/csv/"${name}"_[0-9]*.csv; do
      printf "%s'file:///csv/%s'" "$separator" "${file##*/}"
      separator=', '
    done
    printf '];\n'
  done
  cat "$script_dir/import.cypher"
} | docker compose exec -T neo4j cypher-shell -u neo4j -p oxm_password --fail-fast

# Check that imported Northwind nodes have their business IDs.
invalid=$(docker compose exec -T neo4j cypher-shell -u neo4j -p oxm_password --format plain '
  MATCH (n)
  WHERE (n:Employee AND n.employee_id IS NULL)
     OR (n:Customer AND n.customer_id IS NULL)
     OR (n:CustomerDetail AND n.customer_id IS NULL)
     OR (n:Supplier AND n.supplier_id IS NULL)
     OR (n:Product AND n.product_id IS NULL)
     OR (n:Order AND n.order_id IS NULL)
  RETURN count(n) AS invalid;')
if [[ "$invalid" != $'invalid\n0' ]]; then
  echo "Import contains nodes with missing or invalid business keys: $invalid" >&2
  exit 1
fi
