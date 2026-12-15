# Architecture

MedChain is a single-pharmacy, modular Spring Boot monolith. React/Vite provides the interface and proxies /api to Spring Boot on localhost. MySQL 8.x is the production-target relational database. Flyway creates and versions the schema. H2 is a **test-only** dependency.

```mermaid
flowchart TB
  A[React browser UI] -->|same-origin REST + session cookie + CSRF| B[Spring Security]
  B --> C[REST controllers / validated records]
  C --> D[Feature services]
  D --> E[Spring Data JPA Account repository]
  D --> F[JdbcTemplate transactional SQL]
  E --> G[(MySQL + Flyway)]
  F --> G
  D --> H[PDFBox invoice rendering]
```

JPA/Hibernate is used for accounts. JdbcTemplate is used for inventory, sales, procurement, and reporting because explicit locking, stock updates, and aggregation SQL are easier to review here. Spring's transaction manager applies to both. Controllers contain HTTP plumbing, services implement workflows, and the Db component supplies shared data access helpers.

## Logical ER diagram

```mermaid
erDiagram
    APP_USERS ||--o{ SALES_INVOICES : creates
    APP_USERS ||--o{ PURCHASE_RECEIPTS : records
    APP_USERS ||--o{ AUDIT_LOGS : performs
    MEDICINE_CATEGORIES ||--o{ MEDICINES : classifies
    MEDICINES ||--o{ MEDICINE_BATCHES : has
    SUPPLIERS ||--o{ PURCHASE_RECEIPTS : supplies
    PURCHASE_RECEIPTS ||--|{ PURCHASE_RECEIPT_ITEMS : contains
    MEDICINE_BATCHES ||--o{ PURCHASE_RECEIPT_ITEMS : receives
    SALES_INVOICES ||--|{ INVOICE_ITEMS : contains
    MEDICINES ||--o{ INVOICE_ITEMS : references
    MEDICINE_BATCHES ||--o{ INVOICE_ITEMS : allocates
    SALES_INVOICES ||--|| PAYMENTS : records
    MEDICINE_BATCHES ||--o{ INVENTORY_TRANSACTIONS : tracks
    SALES_INVOICES o|--o{ INVENTORY_TRANSACTIONS : deducts
    PURCHASE_RECEIPTS o|--o{ INVENTORY_TRANSACTIONS : increases
    APP_USERS ||--o{ INVENTORY_TRANSACTIONS : performs
```

## Checkout sequence

1. Client requests a quote. The service merges duplicate medicine quantities and selects sellable, nonexpired batches in ascending expiry date and ID order.
2. Client submits the reviewed total, unique request UUID, customer and confirmed payment method.
3. Transaction starts at READ_COMMITTED and acquires the single stock_guard row with SELECT FOR UPDATE. All receiving, medicine updates, archives and checkouts use this same guard. This sacrifices parallel stock writes for simple consistency in a single-store MVP.
4. Existing request UUID returns the prior invoice only if the canonical request hash matches; otherwise reject.
5. Recalculate FEFO allocation and amounts; reject stale totals, insufficient stock and prescription-required medicine.
6. Insert immutable invoice and allocation lines; deduct stock using conditional SQL; insert ledger, payment and audit records.
7. Commit all or roll back all. PDF is generated only when requested; PDF failure does not reverse a valid sale.

Business rules: expiry on the current business date is conservatively blocked; 90-day near-expiry window; stock value uses sellable balance at batch purchase cost; price and cost for an existing batch cannot be changed through receiving; invoice lines persist old names, batch numbers, costs, prices, taxes and discounts. Total is calculated as subtotal less discount plus tax, rounded half-up per batch allocation. Tax rates are operator-supplied, not an automatic GST compliance engine.

## Security and scope

The first administrator is bootstrapped from environment variables on an empty database. Only administrators register users. Passwords use BCrypt; sessions use HttpOnly cookies and CSRF validation; Vite forwards same-origin API requests. Both MVP roles can perform ordinary pharmacy operations; only admin can access team registration. Do not use this project for actual clinical care or real customer data without additional security, regulatory and pharmacy review.
