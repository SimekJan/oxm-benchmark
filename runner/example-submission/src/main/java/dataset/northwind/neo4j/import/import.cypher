CREATE CONSTRAINT northwind_employee_id FOR (n:Employee) REQUIRE n.employee_id IS UNIQUE;
CREATE CONSTRAINT northwind_customer_id FOR (n:Customer) REQUIRE n.customer_id IS UNIQUE;
CREATE CONSTRAINT northwind_customer_detail_id FOR (n:CustomerDetail) REQUIRE n.customer_id IS UNIQUE;
CREATE CONSTRAINT northwind_supplier_id FOR (n:Supplier) REQUIRE n.supplier_id IS UNIQUE;
CREATE CONSTRAINT northwind_product_id FOR (n:Product) REQUIRE n.product_id IS UNIQUE;
CREATE CONSTRAINT northwind_order_id FOR (n:Order) REQUIRE n.order_id IS UNIQUE;

CALL db.awaitIndexes(300);

UNWIND $employees AS file
LOAD CSV WITH HEADERS FROM file AS row
CALL (row) {
  CREATE (:Employee {
    employee_id: toInteger(row.employee_id), last_name: row.last_name, first_name: row.first_name,
    birth_date: date(row.birth_date), hire_date: date(row.hire_date), city: row.city,
    reports_to: toInteger(row.reports_to)
  })
} IN TRANSACTIONS OF 1000 ROWS;

UNWIND $customers AS file
LOAD CSV WITH HEADERS FROM file AS row
CALL (row) {
  CREATE (:Customer {
    customer_id: toInteger(row.customer_id), company_name: row.company_name, city: row.city
  })
} IN TRANSACTIONS OF 1000 ROWS;

UNWIND $customers_details AS file
LOAD CSV WITH HEADERS FROM file AS row
CALL (row) {
  CREATE (:CustomerDetail {
    customer_id: toInteger(row.customer_id), zip_code: row.zip_code, street_name: row.street_name,
    street_number: row.street_number, currency: row.currency,
    company_code: row.company_code, status: row.status
  })
} IN TRANSACTIONS OF 1000 ROWS;

UNWIND $suppliers AS file
LOAD CSV WITH HEADERS FROM file AS row
CALL (row) {
  CREATE (:Supplier {
    supplier_id: toInteger(row.supplier_id), company_name: row.company_name, city: row.city
  })
} IN TRANSACTIONS OF 1000 ROWS;

UNWIND $products AS file
LOAD CSV WITH HEADERS FROM file AS row
CALL (row) {
  CREATE (:Product {
    product_id: toInteger(row.product_id), product_name: row.product_name, unit_price: toFloat(row.unit_price),
    supplier_id: toInteger(row.supplier_id), category: row.category
  })
} IN TRANSACTIONS OF 1000 ROWS;

UNWIND $orders AS file
LOAD CSV WITH HEADERS FROM file AS row
CALL (row) {
  CREATE (:Order {
    order_id: toInteger(row.order_id), order_date: date(row.order_date),
    employee_id: toInteger(row.employee_id), customer_id: toInteger(row.customer_id)
  })
} IN TRANSACTIONS OF 1000 ROWS;

UNWIND $employees AS file
LOAD CSV WITH HEADERS FROM file AS row
WITH row WHERE row.reports_to IS NOT NULL AND row.reports_to <> ''
CALL (row) {
  OPTIONAL MATCH (employee:Employee {employee_id: toInteger(row.employee_id)})
  OPTIONAL MATCH (manager:Employee {employee_id: toInteger(row.reports_to)})
  CREATE (employee)-[:employee_reports_to]->(manager)
} IN TRANSACTIONS OF 1000 ROWS;

UNWIND $customers_details AS file
LOAD CSV WITH HEADERS FROM file AS row
CALL (row) {
  OPTIONAL MATCH (detail:CustomerDetail {customer_id: toInteger(row.customer_id)})
  OPTIONAL MATCH (customer:Customer {customer_id: toInteger(row.customer_id)})
  CREATE (detail)-[:customer_customer_detail]->(customer)
} IN TRANSACTIONS OF 1000 ROWS;

UNWIND $products AS file
LOAD CSV WITH HEADERS FROM file AS row
WITH row WHERE row.supplier_id IS NOT NULL AND row.supplier_id <> ''
CALL (row) {
  OPTIONAL MATCH (product:Product {product_id: toInteger(row.product_id)})
  OPTIONAL MATCH (supplier:Supplier {supplier_id: toInteger(row.supplier_id)})
  CREATE (product)-[:product_supplier]->(supplier)
} IN TRANSACTIONS OF 1000 ROWS;

UNWIND $orders AS file
LOAD CSV WITH HEADERS FROM file AS row
WITH row WHERE row.customer_id IS NOT NULL AND row.customer_id <> ''
CALL (row) {
  OPTIONAL MATCH (order:Order {order_id: toInteger(row.order_id)})
  OPTIONAL MATCH (customer:Customer {customer_id: toInteger(row.customer_id)})
  CREATE (order)-[:orders_customer]->(customer)
} IN TRANSACTIONS OF 1000 ROWS;

UNWIND $orders AS file
LOAD CSV WITH HEADERS FROM file AS row
WITH row WHERE row.employee_id IS NOT NULL AND row.employee_id <> ''
CALL (row) {
  OPTIONAL MATCH (order:Order {order_id: toInteger(row.order_id)})
  OPTIONAL MATCH (employee:Employee {employee_id: toInteger(row.employee_id)})
  CREATE (order)-[:orders_employee]->(employee)
} IN TRANSACTIONS OF 1000 ROWS;

UNWIND $suppliers_relationships AS file
LOAD CSV WITH HEADERS FROM file AS row
CALL (row) {
  OPTIONAL MATCH (source:Supplier {supplier_id: toInteger(row.suppliers_from_supplier_id)})
  OPTIONAL MATCH (target:Supplier {supplier_id: toInteger(row.suppliers_to_supplier_id)})
  CREATE (source)-[:suppliers_relationships]->(target)
} IN TRANSACTIONS OF 1000 ROWS;

UNWIND $order_product_relationships AS file
LOAD CSV WITH HEADERS FROM file AS row
CALL (row) {
  OPTIONAL MATCH (order:Order {order_id: toInteger(row.orders_order_id)})
  OPTIONAL MATCH (product:Product {product_id: toInteger(row.products_product_id)})
  CREATE (order)-[:order_product_relationships]->(product)
} IN TRANSACTIONS OF 1000 ROWS;
