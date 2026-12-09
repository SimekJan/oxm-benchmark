MATCH (n)
WHERE any(label IN labels(n) WHERE label IN [
  'Employee', 'Customer', 'CustomerDetail',
  'Supplier', 'Product', 'Order'
])
CALL (n) {
  DETACH DELETE n
} IN TRANSACTIONS OF 1000 ROWS;

DROP CONSTRAINT northwind_employee_id IF EXISTS;
DROP CONSTRAINT northwind_customer_id IF EXISTS;
DROP CONSTRAINT northwind_customer_detail_id IF EXISTS;
DROP CONSTRAINT northwind_supplier_id IF EXISTS;
DROP CONSTRAINT northwind_product_id IF EXISTS;
DROP CONSTRAINT northwind_order_id IF EXISTS;

DROP INDEX northwind_employee_employee_id IF EXISTS;
DROP INDEX northwind_customer_customer_id IF EXISTS;
DROP INDEX northwind_supplier_supplier_id IF EXISTS;
DROP INDEX northwind_product_product_id IF EXISTS;
DROP INDEX northwind_order_order_id IF EXISTS;
