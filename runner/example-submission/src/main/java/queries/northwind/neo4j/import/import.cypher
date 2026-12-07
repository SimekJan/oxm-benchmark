CREATE CONSTRAINT northwind_employee_id FOR (n:Employee) REQUIRE n.id IS UNIQUE;
CREATE CONSTRAINT northwind_customer_id FOR (n:Customer) REQUIRE n.id IS UNIQUE;
CREATE CONSTRAINT northwind_customer_detail_id FOR (n:CustomerDetail) REQUIRE n.id IS UNIQUE;
CREATE CONSTRAINT northwind_supplier_id FOR (n:Supplier) REQUIRE n.id IS UNIQUE;
CREATE CONSTRAINT northwind_product_id FOR (n:Product) REQUIRE n.id IS UNIQUE;
CREATE CONSTRAINT northwind_order_id FOR (n:Order) REQUIRE n.id IS UNIQUE;

CREATE INDEX northwind_employee_employee_id FOR (n:Employee) ON (n.employee_id);
CREATE INDEX northwind_customer_customer_id FOR (n:Customer) ON (n.customer_id);
CREATE INDEX northwind_supplier_supplier_id FOR (n:Supplier) ON (n.supplier_id);
CREATE INDEX northwind_product_product_id FOR (n:Product) ON (n.product_id);
CREATE INDEX northwind_order_order_id FOR (n:Order) ON (n.order_id);

CALL db.awaitIndexes(300);

LOAD CSV WITH HEADERS FROM 'file:///csv/employees_0.csv' AS row
CALL (row) {
  CREATE (:Employee {
    id: toInteger(row.id), employee_id: toInteger(row.employee_id),
    last_name: row.last_name, first_name: row.first_name,
    birth_date: date(row.birth_date), hire_date: date(row.hire_date), city: row.city,
    reports_to: toInteger(row.reports_to)
  })
} IN TRANSACTIONS OF 1000 ROWS;

LOAD CSV WITH HEADERS FROM 'file:///csv/customers_0.csv' AS row
CALL (row) {
  CREATE (:Customer {
    id: toInteger(row.id), customer_id: toInteger(row.customer_id),
    company_name: row.company_name, city: row.city
  })
} IN TRANSACTIONS OF 1000 ROWS;

LOAD CSV WITH HEADERS FROM 'file:///csv/customers_details_0.csv' AS row
CALL (row) {
  CREATE (:CustomerDetail {
    id: toInteger(row.id), customer_id: toInteger(row.customer_id),
    company_address: row.company_address, currency: row.currency,
    company_code: row.company_code, status: row.status
  })
} IN TRANSACTIONS OF 1000 ROWS;

LOAD CSV WITH HEADERS FROM 'file:///csv/suppliers_0.csv' AS row
CALL (row) {
  CREATE (:Supplier {
    id: toInteger(row.id), supplier_id: toInteger(row.supplier_id),
    company_name: row.company_name, city: row.city
  })
} IN TRANSACTIONS OF 1000 ROWS;

LOAD CSV WITH HEADERS FROM 'file:///csv/products_0.csv' AS row
CALL (row) {
  CREATE (:Product {
    id: toInteger(row.id), product_id: toInteger(row.product_id),
    product_name: row.product_name, unit_price: toFloat(row.unit_price),
    supplier_id: toInteger(row.supplier_id), category: row.category
  })
} IN TRANSACTIONS OF 1000 ROWS;

LOAD CSV WITH HEADERS FROM 'file:///csv/orders_0.csv' AS row
CALL (row) {
  CREATE (:Order {
    id: toInteger(row.id), order_id: toInteger(row.order_id),
    order_date: date(row.order_date), employee_id: toInteger(row.employee_id),
    customer_id: toInteger(row.customer_id)
  })
} IN TRANSACTIONS OF 1000 ROWS;

LOAD CSV WITH HEADERS FROM 'file:///csv/employees_0.csv' AS row
WITH row WHERE row.reports_to IS NOT NULL AND row.reports_to <> ''
CALL (row) {
  MATCH (employee:Employee {id: toInteger(row.id)})
  OPTIONAL MATCH (manager:Employee {id: toInteger(row.reports_to)})
  CREATE (employee)-[:employee_reports_to]->(manager)
} IN TRANSACTIONS OF 1000 ROWS;

LOAD CSV WITH HEADERS FROM 'file:///csv/customers_details_0.csv' AS row
WITH row WHERE row.customer_id IS NOT NULL AND row.customer_id <> ''
CALL (row) {
  MATCH (detail:CustomerDetail {id: toInteger(row.id)})
  OPTIONAL MATCH (customer:Customer {id: toInteger(row.customer_id)})
  CREATE (detail)-[:customer_customer_detail]->(customer)
} IN TRANSACTIONS OF 1000 ROWS;

LOAD CSV WITH HEADERS FROM 'file:///csv/products_0.csv' AS row
WITH row WHERE row.supplier_id IS NOT NULL AND row.supplier_id <> ''
CALL (row) {
  MATCH (product:Product {id: toInteger(row.id)})
  OPTIONAL MATCH (supplier:Supplier {id: toInteger(row.supplier_id)})
  CREATE (product)-[:product_supplier]->(supplier)
} IN TRANSACTIONS OF 1000 ROWS;

LOAD CSV WITH HEADERS FROM 'file:///csv/orders_0.csv' AS row
WITH row WHERE row.customer_id IS NOT NULL AND row.customer_id <> ''
CALL (row) {
  MATCH (order:Order {id: toInteger(row.id)})
  OPTIONAL MATCH (customer:Customer {id: toInteger(row.customer_id)})
  CREATE (order)-[:orders_customer]->(customer)
} IN TRANSACTIONS OF 1000 ROWS;

LOAD CSV WITH HEADERS FROM 'file:///csv/orders_0.csv' AS row
WITH row WHERE row.employee_id IS NOT NULL AND row.employee_id <> ''
CALL (row) {
  MATCH (order:Order {id: toInteger(row.id)})
  OPTIONAL MATCH (employee:Employee {id: toInteger(row.employee_id)})
  CREATE (order)-[:orders_employee]->(employee)
} IN TRANSACTIONS OF 1000 ROWS;

LOAD CSV WITH HEADERS FROM 'file:///csv/suppliers_relationships_0.csv' AS row
CALL (row) {
  OPTIONAL MATCH (source:Supplier {id: toInteger(row.suppliers_from_id)})
  OPTIONAL MATCH (target:Supplier {id: toInteger(row.suppliers_to_id)})
  CREATE (source)-[:suppliers_relationships]->(target)
} IN TRANSACTIONS OF 1000 ROWS;

LOAD CSV WITH HEADERS FROM 'file:///csv/order_product_relationships_0.csv' AS row
CALL (row) {
  OPTIONAL MATCH (order:Order {id: toInteger(row.orders_id)})
  OPTIONAL MATCH (product:Product {id: toInteger(row.products_id)})
  CREATE (order)-[:order_product_relationships]->(product)
} IN TRANSACTIONS OF 1000 ROWS;
