#!/usr/bin/env bash
set -euo pipefail

# The CSV headers must match the PostgreSQL import; the typed headers are fed to mongoimport.
tables=(
  'employees|id,employee_id,last_name,first_name,birth_date,hire_date,city,reports_to|id.int64(),employee_id.int64(),last_name.string(),first_name.string(),birth_date.date(2006-01-02),hire_date.date(2006-01-02),city.string(),reports_to.int64()'
  'customers|id,customer_id,company_name,city|id.int64(),customer_id.int64(),company_name.string(),city.string()'
  'customers_details|id,customer_id,company_address,currency,company_code,status|id.int64(),customer_id.int64(),company_address.string(),currency.string(),company_code.string(),status.string()'
  'suppliers|id,supplier_id,company_name,city|id.int64(),supplier_id.int64(),company_name.string(),city.string()'
  'products|id,product_id,product_name,unit_price,supplier_id,category|id.int64(),product_id.int64(),product_name.string(),unit_price.double(),supplier_id.int64(),category.string()'
  'orders|id,order_id,order_date,employee_id,customer_id|id.int64(),order_id.int64(),order_date.date(2006-01-02),employee_id.int64(),customer_id.int64()'
  'suppliers_relationships|suppliers_from_id,suppliers_to_id|suppliers_from_id.int64(),suppliers_to_id.int64()'
  'order_product_relationships|orders_id,products_id|orders_id.int64(),products_id.int64()'
)

for table in "${tables[@]}"; do
  IFS='|' read -r collection expected_header fields <<< "$table"
  file="./generatedData/csv/${collection}_0.csv"
  if [[ ! -r "$file" ]]; then
    echo "Cannot read $file" >&2
    exit 1
  fi
  IFS= read -r header < "$file" || { echo "Cannot read header from $file" >&2; exit 1; }
  header=${header%$'\r'}
  if [[ "$header" != "$expected_header" ]]; then
    echo "Unexpected header in $file: $header" >&2
    exit 1
  fi
done

docker compose exec -T mongo mongosh --quiet northwind --eval '
  const names = ["employees", "customers", "customers_details", "suppliers",
    "products", "orders", "suppliers_relationships", "order_product_relationships"];
  const existing = db.getCollectionNames().filter(name => names.includes(name));
  if (existing.length) {
    throw new Error("Northwind collections already exist: " + existing.join(", "));
  }
'

for table in "${tables[@]}"; do
  IFS='|' read -r collection expected_header fields <<< "$table"
  docker compose exec -T mongo bash -o pipefail -c '
    { printf "%s\n" "$1"; tail -n +2 "$2"; } |
      mongoimport --db northwind --collection "$3" --type csv --headerline \
        --columnsHaveTypes --ignoreBlanks --stopOnError
  ' _ "$fields" "/generatedData/csv/${collection}_0.csv" "$collection"
done

docker compose exec -T mongo mongosh --quiet northwind --eval '
  for (const name of ["employees", "customers", "customers_details", "suppliers", "products", "orders"]) {
    db.getCollection(name).createIndex({ id: 1 }, { unique: true });
  }
  for (const [name, field] of [["employees", "employee_id"], ["customers", "customer_id"],
    ["suppliers", "supplier_id"], ["products", "product_id"], ["orders", "order_id"]]) {
    db.getCollection(name).createIndex({ [field]: 1 });
  }
  db.suppliers_relationships.createIndex({ suppliers_from_id: 1, suppliers_to_id: 1 }, { unique: true });
  db.order_product_relationships.createIndex({ orders_id: 1, products_id: 1 }, { unique: true });

  db.orders.aggregate([
    {
      $lookup: {
        from: "order_product_relationships",
        localField: "id",
        foreignField: "orders_id",
        as: "relationships"
      }
    },
    {
      $lookup: {
        from: "products",
        localField: "relationships.products_id",
        foreignField: "id",
        as: "products"
      }
    },
    {
      $set: {
        products: {
          $map: {
            input: "$products",
            as: "product",
            in: "$$product._id"
          }
        }
      }
    },
    { $project: { _id: 1, products: 1 } }
  ]).forEach(order => {
    db.orders.updateOne(
      { _id: order._id },
      { $set: { products: order.products } }
    );
  });

  db.products.aggregate([
    {
      $lookup: {
        from: "order_product_relationships",
        localField: "id",
        foreignField: "products_id",
        as: "relationships"
      }
    },
    {
      $lookup: {
        from: "orders",
        localField: "relationships.orders_id",
        foreignField: "id",
        as: "orders"
      }
    },
    {
      $set: {
        orders: {
          $map: {
            input: "$orders",
            as: "order",
            in: "$$order._id"
          }
        }
      }
    },
    { $project: { _id: 1, orders: 1 } }
  ]).forEach(product => {
    db.products.updateOne(
      { _id: product._id },
      { $set: { orders: product.orders } }
    );
  });
'
