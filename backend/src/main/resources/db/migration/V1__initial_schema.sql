CREATE TABLE app_users (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 name VARCHAR(100) NOT NULL,
 email VARCHAR(190) NOT NULL UNIQUE,
 password_hash VARCHAR(100) NOT NULL,
 role VARCHAR(20) NOT NULL CHECK (role IN ('ADMIN','PHARMACIST')),
 active BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE medicine_categories (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(100) NOT NULL UNIQUE
);
CREATE TABLE medicines (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 sku VARCHAR(64) NOT NULL UNIQUE,
 name VARCHAR(180) NOT NULL,
 category_id BIGINT NOT NULL,
 manufacturer VARCHAR(180) NOT NULL,
 composition VARCHAR(500) NOT NULL DEFAULT '',
 unit VARCHAR(40) NOT NULL DEFAULT 'unit',
 minimum_stock INT NOT NULL CHECK (minimum_stock >= 0),
 tax_rate DECIMAL(5,2) NOT NULL CHECK (tax_rate BETWEEN 0 AND 100),
 prescription_required BOOLEAN NOT NULL DEFAULT FALSE,
 active BOOLEAN NOT NULL DEFAULT TRUE,
 FOREIGN KEY (category_id) REFERENCES medicine_categories(id)
);
CREATE TABLE suppliers (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(180) NOT NULL,
 contact VARCHAR(100) NOT NULL DEFAULT '', email VARCHAR(190) NOT NULL DEFAULT '',
 address VARCHAR(500) NOT NULL DEFAULT ''
);
CREATE TABLE medicine_batches (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, medicine_id BIGINT NOT NULL,
 batch_number VARCHAR(80) NOT NULL,
 manufactured_on DATE NOT NULL, expires_on DATE NOT NULL,
 purchase_price DECIMAL(12,2) NOT NULL CHECK (purchase_price >= 0),
 selling_price DECIMAL(12,2) NOT NULL CHECK (selling_price >= 0),
 quantity INT NOT NULL CHECK (quantity >= 0),
 status VARCHAR(20) NOT NULL DEFAULT 'SELLABLE' CHECK (status IN ('SELLABLE','QUARANTINED')),
 UNIQUE (medicine_id,batch_number),
 CHECK (expires_on > manufactured_on),
 FOREIGN KEY (medicine_id) REFERENCES medicines(id)
);
CREATE INDEX ix_batches_fefo ON medicine_batches(medicine_id,status,expires_on,id);
CREATE TABLE purchase_receipts (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, supplier_id BIGINT NOT NULL,
 reference_no VARCHAR(100) NOT NULL, received_at TIMESTAMP NOT NULL,
 received_by BIGINT NOT NULL, total_cost DECIMAL(18,2) NOT NULL,
 UNIQUE(supplier_id,reference_no),
 FOREIGN KEY(supplier_id) REFERENCES suppliers(id),
 FOREIGN KEY(received_by) REFERENCES app_users(id)
);
CREATE TABLE purchase_receipt_items (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, receipt_id BIGINT NOT NULL,
 batch_id BIGINT NOT NULL, quantity INT NOT NULL CHECK(quantity > 0),
 unit_cost DECIMAL(12,2) NOT NULL,
 FOREIGN KEY(receipt_id) REFERENCES purchase_receipts(id),
 FOREIGN KEY(batch_id) REFERENCES medicine_batches(id)
);
CREATE TABLE sales_invoices (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, invoice_number VARCHAR(50) NOT NULL UNIQUE,
 request_key VARCHAR(36) NOT NULL UNIQUE, request_hash VARCHAR(64) NOT NULL,
 customer_name VARCHAR(180) NOT NULL, created_at TIMESTAMP NOT NULL, created_by BIGINT NOT NULL,
 subtotal DECIMAL(18,2) NOT NULL, discount DECIMAL(18,2) NOT NULL, tax DECIMAL(18,2) NOT NULL,
 total DECIMAL(18,2) NOT NULL, discount_rate DECIMAL(5,2) NOT NULL,
 FOREIGN KEY(created_by) REFERENCES app_users(id)
);
CREATE INDEX ix_invoice_date ON sales_invoices(created_at);
CREATE TABLE invoice_items (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, invoice_id BIGINT NOT NULL,
 medicine_id BIGINT NOT NULL, batch_id BIGINT NOT NULL,
 medicine_name VARCHAR(180) NOT NULL, batch_number VARCHAR(80) NOT NULL,
 quantity INT NOT NULL CHECK(quantity > 0), unit_price DECIMAL(12,2) NOT NULL,
 unit_cost DECIMAL(12,2) NOT NULL, tax_rate DECIMAL(5,2) NOT NULL,
 subtotal DECIMAL(18,2) NOT NULL, discount DECIMAL(18,2) NOT NULL,
 tax DECIMAL(18,2) NOT NULL, total DECIMAL(18,2) NOT NULL,
 FOREIGN KEY(invoice_id) REFERENCES sales_invoices(id),
 FOREIGN KEY(medicine_id) REFERENCES medicines(id),
 FOREIGN KEY(batch_id) REFERENCES medicine_batches(id)
);
CREATE TABLE payments (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, invoice_id BIGINT NOT NULL UNIQUE,
 method VARCHAR(12) NOT NULL CHECK(method IN ('CASH','UPI','CARD')),
 amount DECIMAL(18,2) NOT NULL, recorded_at TIMESTAMP NOT NULL,
 FOREIGN KEY(invoice_id) REFERENCES sales_invoices(id)
);
CREATE TABLE inventory_transactions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, batch_id BIGINT NOT NULL,
 movement VARCHAR(20) NOT NULL CHECK(movement IN ('PURCHASE','SALE')),
 quantity_change INT NOT NULL CHECK(quantity_change <> 0),
 receipt_id BIGINT, invoice_id BIGINT, performed_by BIGINT NOT NULL, created_at TIMESTAMP NOT NULL,
 FOREIGN KEY(batch_id) REFERENCES medicine_batches(id),
 FOREIGN KEY(receipt_id) REFERENCES purchase_receipts(id),
 FOREIGN KEY(invoice_id) REFERENCES sales_invoices(id),
 FOREIGN KEY(performed_by) REFERENCES app_users(id)
);
CREATE INDEX ix_movements_batch ON inventory_transactions(batch_id,created_at);
CREATE TABLE audit_logs (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, action VARCHAR(80) NOT NULL,
 entity_id BIGINT NOT NULL, created_at TIMESTAMP NOT NULL,
 FOREIGN KEY(user_id) REFERENCES app_users(id)
);
-- One transactional guard row serializes inventory mutations in the single-store MVP.
CREATE TABLE stock_guard (id INT PRIMARY KEY);
INSERT INTO stock_guard(id) VALUES (1);
