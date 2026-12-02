CREATE TABLE employees (
    id bigint PRIMARY KEY,
    employee_id bigint,
    last_name varchar(20) NOT NULL,
    first_name varchar(20) NOT NULL,
    birth_date date,
    hire_date date,
    city varchar(25),
    reports_to bigint
);

CREATE TABLE customers (
    id bigint PRIMARY KEY,
    customer_id bigint,
    company_name varchar(40) NOT NULL,
    city varchar(25)
);

CREATE TABLE customers_details (
    id bigint PRIMARY KEY,
    customer_id bigint,
    company_address varchar(60),
    currency varchar(30),
    company_code varchar(30),
    status varchar(30)
);

CREATE TABLE suppliers (
    id bigint PRIMARY KEY,
    supplier_id bigint,
    company_name varchar(40) NOT NULL,
    city varchar(25)
);

CREATE TABLE products (
    id bigint PRIMARY KEY,
    product_id bigint,
    product_name varchar(40) NOT NULL,
    unit_price double precision,
    supplier_id bigint,
    category varchar(255)
);

CREATE TABLE orders (
    id bigint PRIMARY KEY,
    order_id bigint,
    order_date date,
    employee_id bigint,
    customer_id bigint
);

--- many-to-many relationships
CREATE TABLE suppliers_relationships (
    suppliers_from_id bigint NOT NULL,
    suppliers_to_id bigint NOT NULL,
    PRIMARY KEY (suppliers_from_id, suppliers_to_id)
);

CREATE TABLE order_product_relationships (
    orders_id bigint NOT NULL,
    products_id bigint NOT NULL,
    PRIMARY KEY (orders_id, products_id)
);

-- Import CSV files whose headers match the column lists.
COPY employees (id, employee_id, last_name, first_name, birth_date, hire_date, city, reports_to)
    FROM '/generatedData/csv/employees_0.csv' WITH (FORMAT csv, HEADER MATCH);
COPY customers (id, customer_id, company_name, city)
    FROM '/generatedData/csv/customers_0.csv' WITH (FORMAT csv, HEADER MATCH);
COPY customers_details (id, customer_id, company_address, currency, company_code, status)
    FROM '/generatedData/csv/customers_details_0.csv' WITH (FORMAT csv, HEADER MATCH);
COPY suppliers (id, supplier_id, company_name, city)
    FROM '/generatedData/csv/suppliers_0.csv' WITH (FORMAT csv, HEADER MATCH);
COPY products (id, product_id, product_name, unit_price, supplier_id, category)
    FROM '/generatedData/csv/products_0.csv' WITH (FORMAT csv, HEADER MATCH);
COPY orders (id, order_id, order_date, employee_id, customer_id)
    FROM '/generatedData/csv/orders_0.csv' WITH (FORMAT csv, HEADER MATCH);
COPY suppliers_relationships (suppliers_from_id, suppliers_to_id)
    FROM '/generatedData/csv/suppliers_relationships_0.csv' WITH (FORMAT csv, HEADER MATCH);
COPY order_product_relationships (orders_id, products_id)
    FROM '/generatedData/csv/order_product_relationships_0.csv' WITH (FORMAT csv, HEADER MATCH);

-- Add foreign key constraints after loading.
ALTER TABLE employees ADD CONSTRAINT employees_reports_to_fk
    FOREIGN KEY (reports_to) REFERENCES employees(id) NOT VALID;

ALTER TABLE orders ADD CONSTRAINT orders_customers_fk
    FOREIGN KEY (customer_id) REFERENCES customers(id) NOT VALID;

ALTER TABLE orders ADD CONSTRAINT orders_employees_fk
    FOREIGN KEY (employee_id) REFERENCES employees(id) NOT VALID;

ALTER TABLE products ADD CONSTRAINT products_suppliers_fk
    FOREIGN KEY (supplier_id) REFERENCES suppliers(id) NOT VALID;

ALTER TABLE suppliers_relationships
    ADD CONSTRAINT suppliers_relationships_supplier_fk
    FOREIGN KEY (suppliers_from_id) REFERENCES suppliers(id) NOT VALID;

ALTER TABLE suppliers_relationships
    ADD CONSTRAINT suppliers_relationships_supplied_to_fk
    FOREIGN KEY (suppliers_to_id) REFERENCES suppliers(id) NOT VALID;

ALTER TABLE order_product_relationships
    ADD CONSTRAINT order_product_relationships_order_fk
    FOREIGN KEY (orders_id) REFERENCES orders(id) NOT VALID;

ALTER TABLE order_product_relationships
    ADD CONSTRAINT order_product_relationships_product_fk
    FOREIGN KEY (products_id) REFERENCES products(id) NOT VALID;

ALTER TABLE customers_details
    ADD CONSTRAINT customers_details_customers_fk
    FOREIGN KEY (customer_id) REFERENCES customers(id) NOT VALID;

--- Create indexes
CREATE INDEX idx_employee_id ON employees (employee_id);
CREATE INDEX idx_customer_id ON customers (customer_id);
CREATE INDEX idx_supplier_id ON suppliers (supplier_id);
CREATE INDEX idx_product_id ON products (product_id);
CREATE INDEX idx_order_id ON orders (order_id);
