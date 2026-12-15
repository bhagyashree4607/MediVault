# MedChain QA and Release Verification Report

**15 December 2026 | Release candidate v1.1-rc1**

## Release decision

HOLD - release candidate only. Core workflows passed within the isolated H2 environment, but native MySQL, Windows installation, live browser, Postman collection execution, production security and remote GitHub rules are pending. Functional cancellation and returns are absent. Do not label this a production-ready or approved final release.

## Testing objectives

Verify inventory/billing atomicity, FEFO, input validation, data and environment separation, role restrictions, audit traceability and API behavior. Provide a repeatable independent reviewer workflow and document the actual verification boundary.

## Methodology

Source review; JUnit 5 unit tests; Spring Boot Test and MockMvc with H2 in MySQL mode and actual Flyway migrations; Mockito for failure simulation and clock; Node test runner, Vitest and React Testing Library (jsdom); live HTTP with real Tomcat, cookies and Vite proxy; npm advisory scan. Postman collections prepared but not run. Test inputs and identities are synthetic and reset on each fresh in-memory DB.

## Environment

15 Dec 2026. Linux sandbox; OpenJDK 21.0.13.1, Maven 3.9.11, Spring Boot 3.5.16, H2 2.3.232, Node 24.24, Vite 6.4.6, Vitest 5.1.2. Native MySQL unavailable (Unix-domain socket bind denied); Chromium wrapper had no installed executable. Tests use QA-only in-memory medchain-test, not production.

## Summary

65 documented scenarios; 56 PASS, 0 FAIL, 9 NOT RUN. Separately, 16 Java test methods and 8 frontend test methods passed in the executed suites. Scenarios and methods are not one-to-one.

## Defects identified and corrected

D-01 High: no reviewer role / broad method permissions -> separate role, explicit API allowlist, actor checks; retested RBAC. D-02 High: test targets insufficiently separated -> QA/review/dev/prod guard and empty-schema check; policy tests pass, MySQL grants pending. D-03 Medium: no login throttling -> bounded single-instance throttle; tested five failures and cooldown. D-04 Medium: CSV formula prefixes could bypass escaping using leading whitespace -> CSV helper fixed and tested. D-05 Medium: database diagnostics and missing request parameters not handled consistently -> generic 503/400 and tests. D-06 Medium: audit not exposed for admin inspection -> actor/time audit endpoint; tested. D-07 Open: no return/cancellation implementation. D-08 Open: native MySQL/browser/Windows and remote release gate not verified.

## Retesting and evidence

The initial expanded suites reported 16 Java and 8 frontend tests passing. Additional permission assertions and stricter allowlist were added, then Java clean verify and the live HTTP smoke were rerun. The separate clean-source build first failed offline due to a missing cached npm package (ENOTCACHED); normal online npm ci succeeded on retry, followed by all frontend tests/build; the clean-source Java build also passed. Machine-readable JUnit method-level results, frontend summary, live HTTP results, and npm audit are included in docs/evidence. Raw logs with environment properties are intentionally excluded.

## Remaining limitations and sign-off

Real MySQL behavior, migrations against an existing MySQL v1 database, database outage/recovery, production grants/HTTPS, full browser workflows, Postman execution, native Windows clean install, return/refund workflows, independent penetration testing, backup/recovery, and remote branch rules need independent verification. A reviewer must see synthetic data only; a privileged DBA can modify audit tables. No security guarantee. Only the repository owner and authorised maintainers can enforce remote merge policies.

## Detailed test register

PASS = executed assertions passed in stated environment; NOT RUN = not executed, incomplete or not implemented; FAIL = executed and failed. Each scenario is traceable to source tests or manual gate.

### AUTH-01 - Valid administrator login (PASS)

- **Module:** Authentication
- **Preconditions:** Fresh QA DB migrated, bootstrap account exists
- **Test Input:** Generated admin email/password
- **Steps:** GET CSRF; POST login; refresh CSRF; GET protected resource
- **Expected:** 200, authenticated session
- **Actual:** Admin session established; protected requests succeeded
- **Evidence:** WorkflowTest.authAndRoleProtection; LIVE-01
- **Remarks:** Isolated H2 test data only.

### AUTH-02 - Invalid credentials (PASS)

- **Module:** Authentication
- **Preconditions:** Anonymous session with CSRF
- **Test Input:** Valid test email, random incorrect password
- **Steps:** POST login
- **Expected:** 401, generic response
- **Actual:** 401 returned
- **Evidence:** WorkflowTest.authAndRoleProtection
- **Remarks:** Isolated H2 test data only.

### AUTH-03 - Admin employee registration and duplicate/invalid role (PASS)

- **Module:** Authentication
- **Preconditions:** Admin signed in
- **Test Input:** Unique pharmacist; same email; ROOT role
- **Steps:** POST /admin/users three times; log in as new employee
- **Expected:** 201, 409 duplicate, 400 invalid role, pharmacist login succeeds
- **Actual:** All status assertions passed
- **Evidence:** WorkflowTest.authAndRoleProtection
- **Remarks:** Isolated H2 test data only.

### AUTH-04 - Password storage and safe user response (PASS)

- **Module:** Authentication
- **Preconditions:** QA reviewer exists
- **Test Input:** Generated reviewer password
- **Steps:** Query stored hash; BCrypt matches; GET admin list
- **Expected:** Hash verifies; no plaintext or hash in response
- **Actual:** BCrypt verified; neither secret nor hash present in user list
- **Evidence:** WorkflowTest.hostileInputPasswordHashAndAuthenticationThrottle
- **Remarks:** Isolated H2 test data only.

### AUTH-05 - Logout and session protection (PASS)

- **Module:** Authentication
- **Preconditions:** Reviewer session
- **Test Input:** Valid logout CSRF
- **Steps:** POST logout; request protected dashboard without session
- **Expected:** 204, then 401
- **Actual:** 204 and 401 observed
- **Evidence:** WorkflowTest.reviewerCanInspectButCannotMutate; LIVE-02
- **Remarks:** Isolated H2 test data only.

### AUTH-06 - Repeated failed login (PASS)

- **Module:** Authentication
- **Preconditions:** Anonymous CSRF session
- **Test Input:** Five failed attempts on a new email; sixth attempt
- **Steps:** POST /auth/login 6 times
- **Expected:** First five 401; sixth 429
- **Actual:** Expected status sequence observed; mock clock confirmed cooldown
- **Evidence:** WorkflowTest.hostileInputPasswordHashAndAuthenticationThrottle; SecurityPolicyTest.throttleExpires
- **Remarks:** Single instance IP/account throttling; distributed brute-force resistance not established.

### RBAC-01 - Unauthenticated API access (PASS)

- **Module:** Permissions
- **Preconditions:** No logged-in user
- **Test Input:** GET catalogue; POST catalogue with CSRF
- **Steps:** Send both requests
- **Expected:** 401, no operation
- **Actual:** 401 returned for both
- **Evidence:** WorkflowTest.authAndRoleProtection
- **Remarks:** Isolated H2 test data only.

### RBAC-02 - Pharmacist cannot access admin API (PASS)

- **Module:** Permissions
- **Preconditions:** Pharmacist logged in
- **Test Input:** GET admin/users
- **Steps:** Request admin list; GET medicines
- **Expected:** 403 admin, 200 catalogue
- **Actual:** Both status assertions passed
- **Evidence:** WorkflowTest.authAndRoleProtection
- **Remarks:** Isolated H2 test data only.

### RBAC-03 - Reviewer authenticated, allowed views (PASS)

- **Module:** Permissions
- **Preconditions:** Bootstrapped reviewer; synthetic invoice and stock
- **Test Input:** Dashboard, medicines, batches, ledger, suppliers, purchases, invoices, detail, PDF, reports
- **Steps:** Login reviewer; GET each path
- **Expected:** 200 on all; role REVIEWER
- **Actual:** All allowlisted read paths returned 200
- **Evidence:** WorkflowTest.reviewerCanInspectButCannotMutate; LIVE-02
- **Remarks:** Isolated H2 test data only.

### RBAC-04 - Reviewer cannot create or modify records (PASS)

- **Module:** Permissions
- **Preconditions:** Reviewer with valid session AND CSRF; populated database
- **Test Input:** Valid medicine and checkout; POST all mutation endpoints; PUT, PATCH, DELETE
- **Steps:** Send requests; snapshot business counts and batch stock before/after
- **Expected:** 403 on every mutation; no changes
- **Actual:** 403 on all tested requests; identical before/after database snapshot
- **Evidence:** WorkflowTest.reviewerCanInspectButCannotMutate
- **Remarks:** Isolated H2 test data only.

### RBAC-05 - Reviewer cannot reach administrative or settings routes (PASS)

- **Module:** Permissions
- **Preconditions:** Reviewer session
- **Test Input:** GET admin/users, admin/audit, settings; PUT user
- **Steps:** Invoke URLs directly
- **Expected:** 403
- **Actual:** 403 on each
- **Evidence:** WorkflowTest.reviewerCanInspectButCannotMutate
- **Remarks:** Isolated H2 test data only.

### RBAC-06 - Service-layer defence (PASS)

- **Module:** Permissions
- **Preconditions:** Reviewer identity exists
- **Test Input:** Call billing.checkout directly with reviewer actor
- **Steps:** Attempt direct service invocation
- **Expected:** 403 before mutation
- **Actual:** 403; database snapshot identical
- **Evidence:** WorkflowTest.reviewerCanInspectButCannotMutate
- **Remarks:** Isolated H2 test data only.

### INV-01 - Create, read, update and archive catalogue (PASS)

- **Module:** Inventory
- **Preconditions:** Admin; medicine with no remaining stock
- **Test Input:** Synthetic SKU, name, category, manufacturer, tax
- **Steps:** POST medicine; receive; sell; PUT medicine; DELETE/archive
- **Expected:** 201, edit saved, archive flag false; historical prices remain
- **Actual:** Rename and archive checked; invoice item retains 12% original tax
- **Evidence:** WorkflowTest.medicineEditArchiveMultipleItemsAndHistoricalPrices
- **Remarks:** Isolated H2 test data only.

### INV-02 - Duplicate SKU (PASS)

- **Module:** Inventory
- **Preconditions:** Existing medicine
- **Test Input:** Same SKU, another name
- **Steps:** POST duplicate
- **Expected:** 409
- **Actual:** 409 returned
- **Evidence:** WorkflowTest.validationAndDuplicateRequestsPreserveData
- **Remarks:** Isolated H2 test data only.

### INV-03 - Reject missing or negative values (PASS)

- **Module:** Inventory
- **Preconditions:** Admin login
- **Test Input:** Empty medicine body; minimumStock=-1
- **Steps:** POST each payload
- **Expected:** 400; no records changed
- **Actual:** 400; database snapshot identical
- **Evidence:** WorkflowTest.validationAndDuplicateRequestsPreserveData
- **Remarks:** Isolated H2 test data only.

### INV-04 - Archive blocked with remaining physical units (PASS)

- **Module:** Inventory
- **Preconditions:** Medicine has batch units
- **Test Input:** Batch quantity 1
- **Steps:** DELETE medicine
- **Expected:** 409
- **Actual:** 409; later archived only after stock zero
- **Evidence:** WorkflowTest.medicineEditArchiveMultipleItemsAndHistoricalPrices
- **Remarks:** Isolated H2 test data only.

### INV-05 - Search and formatting (PASS)

- **Module:** Inventory
- **Preconditions:** Frontend helper test fixtures
- **Test Input:** Case-insensitive query, SKU, INR/date
- **Steps:** Invoke filterRows and formatting helpers
- **Expected:** Correct matches and formatted values
- **Actual:** Node helper assertions passed
- **Evidence:** format.test.js
- **Remarks:** Isolated H2 test data only.

### BAT-01 - Receipt and FEFO batch allocation (PASS)

- **Module:** Batch management
- **Preconditions:** Two batches with stock 3 + 6
- **Test Input:** First expiry 30 days, second 180; sell 5
- **Steps:** Receive both batches; quote; checkout; read remaining quantities
- **Expected:** First depleted; second remains 4
- **Actual:** 0 early; 4 late; two sale ledger entries
- **Evidence:** WorkflowTest.purchaseFefoInvoicePdfIdempotencyAndReports; LIVE-01
- **Remarks:** Isolated H2 test data only.

### BAT-02 - Negative stock and DB constraints (PASS)

- **Module:** Batch management
- **Preconditions:** Existing stock and test schema
- **Test Input:** Receipt quantity -2; direct SQL quantity=-1
- **Steps:** POST receipt; attempt DB update
- **Expected:** 400; database constraint violation, stock unchanged
- **Actual:** 400; DataIntegrityViolationException; quantity still 2
- **Evidence:** WorkflowTest.validationAndDuplicateRequestsPreserveData
- **Remarks:** Isolated H2 test data only.

### BAT-03 - Expiry date boundary and alerts (PASS)

- **Module:** Expiry
- **Preconditions:** Synthetic batches with today, +90, +91 days
- **Test Input:** Expiry dates today / 90 / 91 days
- **Steps:** GET batches and reports
- **Expected:** Today EXPIRED, 90 NEAR_EXPIRY, 91 VALID
- **Actual:** All three status values matched; expiry report includes today batch
- **Evidence:** WorkflowTest.expiryBoundarySupplierAuditAndReportTotals
- **Remarks:** Isolated H2 test data only.

### BAT-04 - Reject invalid expiry on receipt (PASS)

- **Module:** Expiry
- **Preconditions:** Admin, supplier and medicine
- **Test Input:** Expiry today; manufacture earlier
- **Steps:** POST purchase receipt
- **Expected:** 400; stock not changed
- **Actual:** 400; snapshot identical
- **Evidence:** WorkflowTest.validationAndDuplicateRequestsPreserveData
- **Remarks:** Isolated H2 test data only.

### BAT-05 - Block expired / prescription-only stock (PASS)

- **Module:** Expiry
- **Preconditions:** 2 eligible units, 50 expired units, 3 restricted units
- **Test Input:** Quote unrestricted quantity 3, restricted quantity 1
- **Steps:** Quote and attempt checkout beyond eligible stock
- **Expected:** 409; neither expired nor restricted units consumed
- **Actual:** 409; quantities 2, 50 and 3 unchanged
- **Evidence:** WorkflowTest.rejectsExpiredRestrictedAndInsufficientStock
- **Remarks:** No controlled medicine authorization or clinical recommendation.

### BILL-01 - Calculate discount and tax (PASS)

- **Module:** Billing
- **Preconditions:** Pure BillingMath unit cases
- **Test Input:** Price 10.99 x 3, discount 5%, tax 12%; 100% discount
- **Steps:** Invoke calculate
- **Expected:** 32.97 less 1.65 plus 3.76 = 35.08; zero at 100%
- **Actual:** All decimal assertions passed
- **Evidence:** BillingMathTest.roundsTaxAfterDiscount; fullDiscount
- **Remarks:** Isolated H2 test data only.

### BILL-02 - Invoice and PDF (PASS)

- **Module:** Billing
- **Preconditions:** Two batches, 5 units selected
- **Test Input:** 10% discount, 12% tax
- **Steps:** POST quote; checkout; GET PDF; parse PDF
- **Expected:** 70.56 and valid invoice PDF
- **Actual:** Total 70.56; PDF parsed, invoice number present
- **Evidence:** WorkflowTest.purchaseFefoInvoicePdfIdempotencyAndReports; LIVE-01
- **Remarks:** Isolated H2 test data only.

### BILL-03 - Multiple line items and manual payment (PASS)

- **Module:** Billing
- **Preconditions:** Two different medicines
- **Test Input:** One of each; UPI; zero discount
- **Steps:** Quote/checkout
- **Expected:** 2 invoice lines; stock decreased on both
- **Actual:** 2 items; stock 0 and 1
- **Evidence:** WorkflowTest.medicineEditArchiveMultipleItemsAndHistoricalPrices
- **Remarks:** Isolated H2 test data only.

### BILL-04 - Invalid quantity/customer/payment (PASS)

- **Module:** Billing
- **Preconditions:** Admin, catalogue exists
- **Test Input:** Quantity -1, blank/181-char customer, invalid payment
- **Steps:** POST quote/invoice for each invalid field
- **Expected:** 400; no mutation
- **Actual:** 400 for each; snapshot identical
- **Evidence:** WorkflowTest.validationAndDuplicateRequestsPreserveData
- **Remarks:** Isolated H2 test data only.

### BILL-05 - Idempotent invoice retry (PASS)

- **Module:** Billing
- **Preconditions:** Completed invoice and checkout key
- **Test Input:** Identical request; same key with changed customer
- **Steps:** Repeat POST twice
- **Expected:** Same ID, no second deduction; conflict for changed payload
- **Actual:** Same ID; 4 stock remains; changed request 409
- **Evidence:** WorkflowTest.purchaseFefoInvoicePdfIdempotencyAndReports
- **Remarks:** Isolated H2 test data only.

### BILL-06 - Concurrent competing checkouts (PASS)

- **Module:** Billing
- **Preconditions:** Single batch with 5 units
- **Test Input:** Two threads, quantity 4 each, distinct keys
- **Steps:** Release threads together; await both
- **Expected:** One succeeds, one conflicts; 1 unit remains
- **Actual:** Exactly one successful checkout; 1 unit remains
- **Evidence:** WorkflowTest.concurrentCheckoutDoesNotOversell
- **Remarks:** H2 compatibility-mode only; repeat on MySQL InnoDB.

### BILL-07 - Stale quote and insufficient eligible stock (PASS)

- **Module:** Billing
- **Preconditions:** Eligible stock 2; expired stock 50
- **Test Input:** Requested quantity 3, then wrong expected total
- **Steps:** POST quote and invoice
- **Expected:** 409; no stock changes
- **Actual:** 409; every tested batch unchanged
- **Evidence:** WorkflowTest.rejectsExpiredRestrictedAndInsufficientStock
- **Remarks:** Isolated H2 test data only.

### BILL-08 - Cancellation/return routes unavailable without mutation (PASS)

- **Module:** Billing
- **Preconditions:** Authenticated admin, existing test records
- **Test Input:** POST /invoices/1/cancel and /returns
- **Steps:** Capture DB snapshot; invoke both; recheck
- **Expected:** Unsupported paths blocked; no mutation
- **Actual:** 403 and identical snapshots
- **Evidence:** WorkflowTest.unsupportedCancellationAndReturnDoNotChangeRecords
- **Remarks:** This verifies rejection only; does not validate real returns/cancellations.

### BILL-09 - Functional invoice cancellation and refund (NOT RUN)

- **Module:** Billing
- **Preconditions:** Cancellation service must first be implemented
- **Test Input:** Completed invoice, verified reason and payment reversal
- **Steps:** Cancel once; repeat; reconcile payment, stock and audit
- **Expected:** Atomic reversal, appropriate stock handling, no duplicate refund
- **Actual:** NOT RUN - functionality absent from MVP
- **Evidence:** Not implemented
- **Remarks:** Critical if cancellation is required for final release.

### BILL-10 - Functional medicine return (NOT RUN)

- **Module:** Billing
- **Preconditions:** Return workflow and quarantine policy must first exist
- **Test Input:** Partial/full return, expired/damaged/duplicate return
- **Steps:** Verify item/batch, process refund, segregate returned stock; repeat
- **Expected:** Audited unique return; no unsafe resale, no excess refund
- **Actual:** NOT RUN - functionality absent from MVP
- **Evidence:** Not implemented
- **Remarks:** Do not equate unsupported endpoint denial with completed return workflow.

### SUP-01 - Create and update supplier (PASS)

- **Module:** Suppliers
- **Preconditions:** Admin login
- **Test Input:** Synthetic supplier then valid contact
- **Steps:** POST/PUT supplier; query DB and audit
- **Expected:** 201/200, saved fields and actor/time
- **Actual:** Updated supplier name; actor and timestamp asserted
- **Evidence:** WorkflowTest.expiryBoundarySupplierAuditAndReportTotals
- **Remarks:** Isolated H2 test data only.

### SUP-02 - Invalid supplier email (PASS)

- **Module:** Suppliers
- **Preconditions:** Admin session
- **Test Input:** not-email
- **Steps:** POST supplier
- **Expected:** 400
- **Actual:** 400; snapshot identical
- **Evidence:** WorkflowTest.validationAndDuplicateRequestsPreserveData
- **Remarks:** Isolated H2 test data only.

### PUR-01 - Purchase receipt adds stock (PASS)

- **Module:** Purchases
- **Preconditions:** Supplier and valid medicine
- **Test Input:** Receipt with 2 valid batches
- **Steps:** POST receipt; query batch quantities; sale
- **Expected:** 201 and stock 3 + 6; sale reduces stock
- **Actual:** Receipt succeeded; quantities confirmed
- **Evidence:** WorkflowTest.purchaseFefoInvoicePdfIdempotencyAndReports; LIVE-01
- **Remarks:** Isolated H2 test data only.

### PUR-02 - Duplicate receipt reference (PASS)

- **Module:** Purchases
- **Preconditions:** Original receipt saved
- **Test Input:** Identical supplier and reference
- **Steps:** POST same receipt twice; snapshot
- **Expected:** 409 on second; no additional stock
- **Actual:** 201 then 409; snapshot identical
- **Evidence:** WorkflowTest.validationAndDuplicateRequestsPreserveData
- **Remarks:** Isolated H2 test data only.

### PUR-03 - Rollback on partial item failure (PASS)

- **Module:** Purchases
- **Preconditions:** Valid supplier and one valid item
- **Test Input:** First valid item; second unknown medicine ID
- **Steps:** POST multi-item receipt; query receipt/batch tables
- **Expected:** 404; no partially committed receipt or stock
- **Actual:** 404; zero matching receipt or batches
- **Evidence:** WorkflowTest.purchaseRollbackOnSecondItemFailure
- **Remarks:** Isolated H2 test data only.

### PUR-04 - Unknown supplier (PASS)

- **Module:** Purchases
- **Preconditions:** Existing medicine
- **Test Input:** Nonexistent supplier ID
- **Steps:** POST receipt
- **Expected:** 404; no mutation
- **Actual:** 404; snapshot unchanged
- **Evidence:** WorkflowTest.validationAndDuplicateRequestsPreserveData
- **Remarks:** Isolated H2 test data only.

### DASH-01 - Daily and monthly revenue reconciliation (PASS)

- **Module:** Dashboard
- **Preconditions:** Actual synthetic invoices
- **Test Input:** Today and month time boundaries
- **Steps:** GET dashboard; compare SQL sum directly
- **Expected:** Exact equality of today and month totals
- **Actual:** Both decimal comparisons passed
- **Evidence:** WorkflowTest.expiryBoundarySupplierAuditAndReportTotals
- **Remarks:** Isolated H2 test data only.

### DASH-02 - Stock and alert indicators in UI (PASS)

- **Module:** Dashboard
- **Preconditions:** Live seeded QA app; mocked UI dashboard tests
- **Test Input:** 2 batches, 9 units received, 5 sold
- **Steps:** HTTP GET dashboard and catalogue; reviewer route rendering
- **Expected:** Expected sale and remaining stock; dashboard displayed
- **Actual:** 70.56 daily sale, 4 catalogue units; dashboard rendered in RTL
- **Evidence:** LIVE-01; reviewer.test.jsx: hides write navigation and redirects direct billing route
- **Remarks:** Individual dashboard stock valuation/chart rendering not exhaustively reconciled.

### REP-01 - Sales, low-stock and expiry reconciliation (PASS)

- **Module:** Reports
- **Preconditions:** Valid dated invoices and low/expired batches
- **Test Input:** Today date range
- **Steps:** GET reports; compare SQL sum; inspect low/expiry rows
- **Expected:** Daily revenue exact; low and expired items included
- **Actual:** Total reconciled; low and expiry rows found
- **Evidence:** WorkflowTest.expiryBoundarySupplierAuditAndReportTotals
- **Remarks:** Isolated H2 test data only.

### REP-02 - Reject invalid/missing date range (PASS)

- **Module:** Reports
- **Preconditions:** Admin session
- **Test Input:** No dates; reversed date range
- **Steps:** GET reports twice
- **Expected:** 400
- **Actual:** 400 for both
- **Evidence:** WorkflowTest.validationAndDuplicateRequestsPreserveData
- **Remarks:** Isolated H2 test data only.

### REP-03 - CSV formula injection and quoting (PASS)

- **Module:** Reports
- **Preconditions:** Report helper unit tests
- **Test Input:** Leading equals, plus, whitespace, tab, CR, BOM, quote
- **Steps:** Invoke csvCell
- **Expected:** Formula markers prefixed with apostrophe, quotes doubled
- **Actual:** All six tests/assertions passed
- **Evidence:** format.test.js
- **Remarks:** Spreadsheet application import behavior not independently verified.

### DB-01 - Flyway migration and startup (PASS)

- **Module:** Database
- **Preconditions:** Fresh isolated H2 database
- **Test Input:** V1 and V2 migrations
- **Steps:** Start Spring context and apply migrations
- **Expected:** Schema created, reviewer role constraint changed
- **Actual:** Flyway validated and applied exactly two migrations; bootstrap succeeded
- **Evidence:** Maven clean verify log
- **Remarks:** Isolated H2 test data only.

### DB-02 - Constraints and FK integrity (PASS)

- **Module:** Database
- **Preconditions:** Test DB; existing medicine
- **Test Input:** SQL negative batch quantity; nonexistent medicine reference
- **Steps:** Attempt invalid DML
- **Expected:** Both rejected by database
- **Actual:** Both raised DataIntegrityViolationException
- **Evidence:** WorkflowTest.validationAndDuplicateRequestsPreserveData
- **Remarks:** Isolated H2 test data only.

### DB-03 - Environment isolation policy (PASS)

- **Module:** Database
- **Preconditions:** Unit tests, no production DB
- **Test Input:** QA prod URL; review query overrides; prod insecure cookies
- **Steps:** Invoke EnvironmentGuard.validate
- **Expected:** Wrong targets/profiles rejected
- **Actual:** Valid profiles allowed; tested invalid configurations rejected
- **Evidence:** SecurityPolicyTest.databaseTargetsAreSeparated
- **Remarks:** Actual native MySQL privilege enforcement not tested.

### DB-04 - Database outage response (simulated) (PASS)

- **Module:** Database
- **Preconditions:** Mockito ReportService
- **Test Input:** DataAccessResourceFailureException with internal diagnostic
- **Steps:** MockMvc GET dashboard
- **Expected:** 503 safe message, no internal diagnostics
- **Actual:** 503 and exact generic JSON message
- **Evidence:** SecurityPolicyTest.simulatedDatabaseFailureHasSafe503
- **Remarks:** Mocked failure; not a real server outage or recovery test.

### DB-05 - Real database connection loss/recovery (NOT RUN)

- **Module:** Database
- **Preconditions:** Disposable MySQL service and app
- **Test Input:** Stop service during controlled test; restart
- **Steps:** Observe API/UIs; confirm no partial writes, recovery
- **Expected:** Controlled response; no committed partial transaction
- **Actual:** NOT RUN - native server unavailable
- **Evidence:** Manual MySQL gate
- **Remarks:** Release gate remains open.

### DB-06 - Native MySQL migrations/locking/constraints (NOT RUN)

- **Module:** Database
- **Preconditions:** Fresh medchain_test schema on MySQL 8.4
- **Test Input:** Same integration suite
- **Steps:** Set isolated MEDCHAIN_TEST_DB_*; mvn clean verify
- **Expected:** All Java tests pass on MySQL
- **Actual:** NOT RUN - server unavailable; Unix-domain socket creation denied
- **Evidence:** GitHub CI backend-mysql prepared
- **Remarks:** Critical release gate; H2 is not a substitute for native MySQL.

### SEC-01 - CSRF enforcement (PASS)

- **Module:** Security
- **Preconditions:** Pharmacist or anonymous session
- **Test Input:** Mutation/login without token
- **Steps:** POST medicine and login without valid CSRF
- **Expected:** 403
- **Actual:** 403 for both tested routes
- **Evidence:** WorkflowTest.authAndRoleProtection
- **Remarks:** Isolated H2 test data only.

### SEC-02 - SQL injection representative probe (PASS)

- **Module:** Security
- **Preconditions:** Anonymous/admin test session
- **Test Input:** Login injection string; SQL-like SKU
- **Steps:** POST login and medicine; query exact saved SKU
- **Expected:** Rejected invalid login; SKU stored literally
- **Actual:** 400 login; exact SKU persisted
- **Evidence:** WorkflowTest.hostileInputPasswordHashAndAuthenticationThrottle
- **Remarks:** Representative tests, not exhaustive injection pentest.

### SEC-03 - Stored HTML rendering (PASS)

- **Module:** Security
- **Preconditions:** Synthetic catalogue data in RTL
- **Test Input:** <img src=x onerror=alert(1)>
- **Steps:** Render reviewer inventory
- **Expected:** Text rendered; no img element
- **Actual:** String visible; no img node
- **Evidence:** reviewer.test.jsx: shows inventory, hides mutations and renders hostile HTML as text
- **Remarks:** DOM assertion in jsdom; browser CSP and all fields not audited.

### SEC-04 - Audit accountability (PASS)

- **Module:** Security
- **Preconditions:** Admin records a supplier update
- **Test Input:** Supplier ID, administrator identity
- **Steps:** Read audit DB row and admin API
- **Expected:** Operation, actor, entity ID and timestamp
- **Actual:** Matching update row; actor and timestamp present; reviewer denied audit API
- **Evidence:** WorkflowTest.expiryBoundarySupplierAuditAndReportTotals; reviewerCanInspectButCannotMutate
- **Remarks:** Isolated H2 test data only.

### SEC-05 - Frontend dependency advisory scan (PASS)

- **Module:** Security
- **Preconditions:** Installed lockfile
- **Test Input:** npm audit --json
- **Steps:** Run registry advisory scan
- **Expected:** No reported known advisories
- **Actual:** Registry response total 0 reported vulnerabilities
- **Evidence:** docs/evidence/npm-audit.json
- **Remarks:** Point-in-time result; not an application security certification.

### SEC-06 - Backend SCA, penetration testing and production TLS (NOT RUN)

- **Module:** Security
- **Preconditions:** Real deployment plus scanner/independent tester
- **Test Input:** Dependency advisories, attack probes, TLS/headers/session behavior
- **Steps:** Run Java SCA and independent security review
- **Expected:** No unresolved critical/high-risk findings
- **Actual:** NOT RUN - no complete scanner/production deployment
- **Evidence:** Release gate
- **Remarks:** Release gate remains open.

### UI-01 - Read-only route and control visibility (PASS)

- **Module:** Frontend
- **Preconditions:** Reviewer / operator fixture and RTL
- **Test Input:** Dashboard, inventory, supplier, purchase routes
- **Steps:** Render and navigate; direct /billing; inspect buttons
- **Expected:** Reviewer no write controls, operator still can add/edit
- **Actual:** All relevant UI assertions passed
- **Evidence:** reviewer.test.jsx: multiple read-only presentation cases
- **Remarks:** Isolated H2 test data only.

### UI-02 - Login failure message (PASS)

- **Module:** Frontend
- **Preconditions:** Mock API rejects
- **Test Input:** Email and password submitted
- **Steps:** Fill and submit login form
- **Expected:** Generic invalid credentials shown
- **Actual:** Error displayed
- **Evidence:** reviewer.test.jsx: login surfaces server failure
- **Remarks:** Isolated H2 test data only.

### API-01 - Real HTTP through frontend Vite proxy (PASS)

- **Module:** API integration
- **Preconditions:** Embedded Tomcat and Vite live; isolated QA H2
- **Test Input:** Synthetic medicine, supplier, 2 batches, checkout
- **Steps:** Run live-qa.py; inspect invoice PDF and dashboard
- **Expected:** Live requests succeed; stock 4 and sale 70.56
- **Actual:** HTTP checks passed; stock 4, total 70.56, PDF returned
- **Evidence:** docs/evidence/live-http-results.json (LIVE-01)
- **Remarks:** Isolated H2 test data only.

### API-02 - Live reviewer over proxy (PASS)

- **Module:** API integration
- **Preconditions:** Live H2 review fixture
- **Test Input:** Real login cookie, valid CSRF; allowed GETs and forbidden POSTs
- **Steps:** Run live-qa.py reviewer checks
- **Expected:** GET successful; POST 403; stock unchanged
- **Actual:** Live HTTP checks passed; stock remains 4
- **Evidence:** docs/evidence/live-http-results.json (LIVE-02)
- **Remarks:** Isolated H2 test data only.

### API-03 - Postman operator and reviewer collections (NOT RUN)

- **Module:** API integration
- **Preconditions:** Postman desktop; disposable review DB
- **Test Input:** Provided collections and local test credentials
- **Steps:** Import, seed records, run both collections with cookie jar
- **Expected:** All intended status checks pass
- **Actual:** NOT RUN - Postman application not executed here
- **Evidence:** postman/*.json
- **Remarks:** Release gate remains open.

### UI-03 - Live browser and responsive walkthrough (NOT RUN)

- **Module:** Frontend
- **Preconditions:** Installed browser and live app
- **Test Input:** Desktop and 390px viewport
- **Steps:** Login, review inventory, billing workflow as operator, inspect layout
- **Expected:** Real browser works and no clipping
- **Actual:** NOT RUN - Chromium launch failed, browser binary missing
- **Evidence:** LIVE-03
- **Remarks:** No placeholder screenshots supplied.

### REL-01 - Fresh Windows MySQL installation (NOT RUN)

- **Module:** Release
- **Preconditions:** Clean Windows machine with documented prerequisites
- **Test Input:** Extract ZIP and follow README
- **Steps:** Create DB, run scripts, sign in, execute core workflows
- **Expected:** Successful from clean installation
- **Actual:** NOT RUN - Windows/MySQL host unavailable
- **Evidence:** Manual acceptance
- **Remarks:** Release gate remains open.

### REL-02 - Remote branch protection and access (NOT RUN)

- **Module:** Release
- **Preconditions:** Authorised GitHub repository, separate contributor account
- **Test Input:** Release branch rules + CI
- **Steps:** Attempt unauthorised direct push and PR without checks
- **Expected:** Rejected, only authorised reviewed merge allowed
- **Actual:** NOT RUN - remote repository and rules not configured here
- **Evidence:** docs/REVIEWER_AND_RELEASE.md
- **Remarks:** Release gate remains open.

### REL-03 - Clean source build from separate directory (PASS)

- **Module:** Release
- **Preconditions:** Tracked source copied without node_modules/target
- **Test Input:** npm ci, npm test, npm run build, mvn clean verify
- **Steps:** Extract clean source; reinstall frontend dependencies and rebuild
- **Expected:** Clean Java and frontend build; tests pass
- **Actual:** Fresh source build and automated suites passed
- **Evidence:** docs/evidence/fresh-build.txt
- **Remarks:** Linux with cached Maven dependencies; not a native Windows/MySQL installation.

### REL-04 - Tracked-source secret and generated artifact check (PASS)

- **Module:** Release
- **Preconditions:** Candidate Git source, blank environment and Postman examples
- **Test Input:** Run scripts/check-release.py on Git source
- **Steps:** Check tracked paths, common credential patterns, sample secrets and collection values
- **Expected:** No forbidden files or suspicious token patterns detected
- **Actual:** 0 issues in limited source scan; sample credential fields empty
- **Evidence:** docs/evidence/source-integrity.txt
- **Remarks:** Pattern scan is not exhaustive and remote history review is still required.

## Final verification checklist

- [x] H2 Spring Boot workflow tests and Flyway migrations
- [x] Billing math, FEFO, transactional inventory integration and representative negative tests on H2
- [x] Reviewer backend read-only permissions and frontend role visibility (RTL)
- [x] Live HTTP backend/frontend proxy integration
- [x] Frontend tests and production bundle build
- [ ] Native MySQL suite and real outage handling
- [ ] Browser and Postman walkthrough
- [ ] Fresh Windows MySQL setup
- [ ] Complete cancellation and return/refund feature tests
- [ ] Independent production security verification
- [ ] Remote release branch rules and authorised merge test

- [x] Clean Linux source rebuild (cached Maven dependencies; online npm install)
- [x] Limited tracked-source/secret-pattern scan

Release approval: **WITHHELD**.
