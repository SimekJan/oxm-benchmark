#!/usr/bin/env bash
set -euo pipefail

# The CSV headers must match the PostgreSQL import; the typed headers are fed to mongoimport.
tables=(
  'employees|employee_id,last_name,first_name,birth_date,hire_date,city,reports_to|employee_id.int64(),last_name.string(),first_name.string(),birth_date.date(2006-01-02),hire_date.date(2006-01-02),city.string(),reports_to.int64()'
  'customers|customer_id,company_name,city|customer_id.int64(),company_name.string(),city.string()'
  'customers_details|customer_id,zip_code,street_name,street_number,currency,company_code,status|customer_id.int64(),zip_code.string(),street_name.string(),street_number.string(),currency.string(),company_code.string(),status.string()'
  'suppliers|supplier_id,company_name,city|supplier_id.int64(),company_name.string(),city.string()'
  'products|product_id,product_name,unit_price,supplier_id,category|product_id.int64(),product_name.string(),unit_price.double(),supplier_id.int64(),category.string()'
  'orders|order_id,order_date,employee_id,customer_id|order_id.int64(),order_date.date(2006-01-02),employee_id.int64(),customer_id.int64()'
  'suppliers_relationships|suppliers_from_supplier_id,suppliers_to_supplier_id|suppliers_from_supplier_id.int64(),suppliers_to_supplier_id.int64()'
  'order_product_relationships|orders_order_id,products_product_id|orders_order_id.int64(),products_product_id.int64()'
)

# Checks if the CSV files exist and have the expected headers. It also checks that all batches are present.
shopt -s nullglob
for table in "${tables[@]}"; do
  IFS='|' read -r collection expected_header fields <<< "$table"
  files=(./generatedData/csv/"${collection}"_[0-9]*.csv)
  if (( ${#files[@]} == 0 )); then
    echo "No CSV batches found for $collection" >&2
    exit 1
  fi
  for ((batch = 0; batch < ${#files[@]}; batch++)); do
    if [[ ! -f "./generatedData/csv/${collection}_${batch}.csv" ]]; then
      echo "Missing batch $batch for $collection" >&2
      exit 1
    fi
  done
  for file in "${files[@]}"; do
    [[ "${file##*/}" =~ ^${collection}_[0-9]+\.csv$ && -r "$file" ]] || {
      echo "Invalid or unreadable batch: $file" >&2; exit 1;
    }
    IFS= read -r header < "$file" || { echo "Cannot read header from $file" >&2; exit 1; }
    header=${header%$'\r'}
    if [[ "$header" != "$expected_header" ]]; then
      echo "Unexpected header in $file: $header" >&2
      exit 1
    fi
  done
done

# Checks if the Northwind collections already exist in the MongoDB database.
docker compose exec -T mongo mongosh --quiet northwind --eval '
  const names = ["employees", "customers", "customers_details", "suppliers",
    "products", "orders", "suppliers_relationships", "order_product_relationships"];
  const existing = db.getCollectionNames().filter(name => names.includes(name));
  if (existing.length) {
    throw new Error("Northwind collections already exist: " + existing.join(", "));
  }
'

# Imports the CSV files into the MongoDB collections.
for table in "${tables[@]}"; do
  IFS='|' read -r collection expected_header fields <<< "$table"
  for file in ./generatedData/csv/"${collection}"_[0-9]*.csv; do
    docker compose exec -T mongo bash -o pipefail -c '
      { printf "%s\n" "$1"; tail -n +2 "$2"; } |
        mongoimport --db northwind --collection "$3" --type csv --headerline \
          --columnsHaveTypes --ignoreBlanks --stopOnError
    ' _ "$fields" "/generatedData/csv/${file##*/}" "$collection"
  done
done

# Validate business keys and relationships, create unique indexes, and denormalize order-product references.
docker compose exec -T mongo mongosh --quiet northwind --eval '
  for (const [name, field] of [["employees", "employee_id"], ["customers", "customer_id"],
    ["customers_details", "customer_id"],
    ["suppliers", "supplier_id"], ["products", "product_id"], ["orders", "order_id"]]) {
    if (db.getCollection(name).countDocuments({ [field]: { $exists: false } })) {
      throw new Error("Missing business key in " + name);
    }
    db.getCollection(name).createIndex({ [field]: 1 }, { unique: true });
  }
  db.suppliers_relationships.createIndex({ suppliers_from_supplier_id: 1, suppliers_to_supplier_id: 1 }, { unique: true });
  db.order_product_relationships.createIndex({ orders_order_id: 1, products_product_id: 1 }, { unique: true });

  for (const [source, field, target, key, required] of [
    ["employees", "reports_to", "employees", "employee_id", false],
    ["customers_details", "customer_id", "customers", "customer_id", true],
    ["products", "supplier_id", "suppliers", "supplier_id", false],
    ["orders", "customer_id", "customers", "customer_id", false],
    ["orders", "employee_id", "employees", "employee_id", false],
    ["suppliers_relationships", "suppliers_from_supplier_id", "suppliers", "supplier_id", true],
    ["suppliers_relationships", "suppliers_to_supplier_id", "suppliers", "supplier_id", true],
    ["order_product_relationships", "orders_order_id", "orders", "order_id", true],
    ["order_product_relationships", "products_product_id", "products", "product_id", true]
  ]) {
    const invalid = db.getCollection(source).aggregate([
      ...(required ? [] : [{ $match: { [field]: { $exists: true, $ne: null } } }]),
      { $lookup: { from: target, localField: field, foreignField: key, as: "matched" } },
      { $match: { "matched.0": { $exists: false } } },
      { $limit: 1 }
    ]).hasNext();
    if (invalid) throw new Error("Missing relationship endpoint: " + source + "." + field);
  }

  db.orders.aggregate([
    {
      $lookup: {
        from: "order_product_relationships",
        localField: "order_id",
        foreignField: "orders_order_id",
        as: "relationships"
      }
    },
    {
      $lookup: {
        from: "products",
        localField: "relationships.products_product_id",
        foreignField: "product_id",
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
        localField: "product_id",
        foreignField: "products_product_id",
        as: "relationships"
      }
    },
    {
      $lookup: {
        from: "orders",
        localField: "relationships.orders_order_id",
        foreignField: "order_id",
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
