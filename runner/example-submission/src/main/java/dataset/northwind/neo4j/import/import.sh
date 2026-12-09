#!/usr/bin/env bash
set -euo pipefail

tables=(
  'employees|id,employee_id,last_name,first_name,birth_date,hire_date,city,reports_to'
  'customers|id,customer_id,company_name,city'
  'customers_details|id,customer_id,company_address,currency,company_code,status'
  'suppliers|id,supplier_id,company_name,city'
  'products|id,product_id,product_name,unit_price,supplier_id,category'
  'orders|id,order_id,order_date,employee_id,customer_id'
  'suppliers_relationships|suppliers_from_id,suppliers_to_id'
  'order_product_relationships|orders_id,products_id'
)

for table in "${tables[@]}"; do
  IFS='|' read -r name expected_header <<< "$table"
  file="./generatedData/csv/${name}_0.csv"
  if [[ ! -r "$file" ]]; then
    echo "Cannot read $file" >&2
    exit 1
  fi
  IFS= read -r header < "$file" || { echo "Cannot read header from $file" >&2; exit 1; }
  if [[ "${header%$'\r'}" != "$expected_header" ]]; then
    echo "Unexpected header in $file: $header" >&2
    exit 1
  fi
done

script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
existing=$(docker compose exec -T neo4j cypher-shell -u neo4j -p oxm_password --format plain \
  'MATCH (n) WHERE any(label IN labels(n) WHERE label IN ["Employee", "Customer", "CustomerDetail", "Supplier", "Product", "Order", "NorthwindEmployee", "NorthwindCustomer", "NorthwindCustomerDetail", "NorthwindSupplier", "NorthwindProduct", "NorthwindOrder"]) RETURN count(n) AS existing;')
if [[ "$existing" != $'existing\n0' ]]; then
  echo "Cannot import: Northwind nodes already exist or preflight returned an unexpected result: $existing" >&2
  exit 1
fi

docker compose exec -T neo4j cypher-shell -u neo4j -p oxm_password --fail-fast \
  < "$script_dir/import.cypher"
