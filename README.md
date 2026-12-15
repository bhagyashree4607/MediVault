# MedChain

**Smart Pharmacy & Healthcare Management System**

A Java-first, single-pharmacy management MVP built with React, Vite, Tailwind CSS, Spring Boot and MySQL. The core workflow connects medicine catalogue entries, batch-level receiving, FEFO billing, stock deductions, recorded payments, invoice PDFs and live business reports.

## Features

- Session authentication with BCrypt, CSRF, ADMIN and PHARMACIST roles, isolated REVIEWER role, administrator-controlled employee registration.
- Dashboard with sales, stock, low-stock and expiry indicators, recent invoices and seven-day sales chart.
- Medicine catalogue with create, edit, archive, search, categories, composition, unit, tax, minimum stock and restriction flags.
- Batch-level receiving, supplier contact records, purchase history, date and price validation, stock ledger.
- FEFO (first expiry, first out) allocation, server-side quote, multi-medicine checkout, discount and tax calculations, unique invoices, invoice history and printable PDF.
- Transaction-safe purchase receiving and billing, guarded concurrent stock writes, idempotent checkout, historical prices.
- Sales, stock and expiry reports with CSV export.
- Responsive React interface, empty/loading/error states and protected routes.

## Stack

Java 21, Spring Boot 3.5, Spring Security, Spring Data JPA/Hibernate (accounts), JdbcTemplate (locking and reporting), Maven, MySQL 8.x, Flyway, PDFBox, React 19, Vite, Tailwind CSS, React Router, Lucide, JUnit, MockMvc and H2 (test only). Postman collection and GitHub Actions CI are included.

## Windows quick start

### 1. Install prerequisites

Install a **JDK 21** (not a JRE), Maven 3.9+, Node.js 24 LTS (recommended for the test tools), MySQL Server 8.4 (or MySQL 8.0), and Git. MySQL Workbench and VS Code are recommended.

In PowerShell verify:

```powershell
java -version
javac -version
mvn -v
node -v
npm.cmd -v
git --version
```

Maven must show Java 21. Open the extracted `medchain` folder in VS Code. All command examples start at this folder.

### 2. Create the MySQL database

Start MySQL Server. Open MySQL Workbench and connect as your MySQL administrator. Open `database/create-database.sql`, then execute it (lightning icon). This creates only the `medchain` database. Flyway automatically creates the tables on backend startup; do **not** run the migration manually.

Create a dedicated account in Workbench: **Server → Users and Privileges → Add Account**. Name it `medchain_app`, restrict host to `localhost`, assign a strong local password, and under **Schema Privileges**, grant all schema privileges for `medchain` only. The application account needs DDL privileges to execute its Flyway migrations. Do not grant global privileges. If using a different port, edit the DB_URL in the helper script or use the manual commands below.

### 3. Start backend

From the extracted project root, open a PowerShell terminal:

```powershell
powershell.exe -ExecutionPolicy Bypass -File .\scripts\start-backend.ps1
```

The helper uses the isolated database username and prompts for its password and first administrator name/email/password without echoing secrets. It starts Spring Boot at http://localhost:8080. Keep this terminal running. On the first startup, supply an administrator email and a password of at least 12 characters (maximum 72 UTF-8 bytes). Subsequent launches use the existing stored account; setting the bootstrap variables again does not reset its password. The first launch downloads Maven dependencies.

Alternative manual backend configuration for a custom database (enter secrets through a process-local environment, never place them in source):

```powershell
cd backend
$env:DB_URL = 'jdbc:mysql://localhost:3306/medchain'
$env:DB_USER = 'medchain_app'
$env:DB_PASSWORD = [Net.NetworkCredential]::new('',(Read-Host 'Database password' -AsSecureString)).Password
$env:MEDCHAIN_ADMIN_NAME = Read-Host 'Administrator name'
$env:MEDCHAIN_ADMIN_EMAIL = Read-Host 'Administrator email'
$env:MEDCHAIN_ADMIN_PASSWORD = [Net.NetworkCredential]::new('',(Read-Host 'Administrator password' -AsSecureString)).Password
mvn spring-boot:run
```

The .env.example is a **reference**, not automatically loaded; the script sets environment variables for the running backend.

### 4. Start frontend

Open a second terminal at the project root:

```powershell
powershell.exe -ExecutionPolicy Bypass -File .\scripts\start-frontend.ps1
```

Or run:

```powershell
cd frontend
npm.cmd ci
npm.cmd run dev
```

Visit **http://localhost:5173** and sign in with the administrator you created. Keep both terminals and MySQL running. The React dev server proxies /api calls to Spring Boot; do not open index.html directly. Use the same localhost origin consistently.

### 5. First demonstration

1. Sign in as admin; dashboard starts empty.
2. Add a category and a medicine from **Inventory → Add medicine**. Use a fictional unrestricted item for testing, assign its SKU and unit, and an illustrative tax rate.
3. Add a supplier in **Suppliers**.
4. Open **Purchases**, select supplier, add receipt reference and medicine batch with manufacture date in the past, expiry in the future, prices and stock quantity. Receive the batch. Add another batch with a different future expiry to demonstrate FEFO.
5. Open Inventory to verify quantity and batch records.
6. Select the medicine in **New billing**, enter quantity and discount, calculate the bill, review allocation, then confirm a manually received payment. Check inventory reduction, invoice history and PDF.
7. Open Reports and download a report CSV. Use Team Accounts to register a pharmacist; sign in as that pharmacist and verify the admin page is unavailable.

No default credentials or fake business records are shipped. Demo inputs create actual database records. Do not enter real patient/financial data in a demo.

## Testing

```powershell
cd backend
mvn test
cd ..\frontend
npm.cmd ci
npm.cmd test
npm.cmd run build
```

The default backend suite uses H2 in MySQL compatibility mode; it applies the actual Flyway migration and exercises the application service and HTTP security layer. To run against a real MySQL server, create a **fresh disposable** database named medchain_test with the dedicated medchain_test_app account using database/create-test-database.sql (not your working pharmacy database), then set `MEDCHAIN_TEST_DB_URL`, `MEDCHAIN_TEST_DB_USER`, and `MEDCHAIN_TEST_DB_PASSWORD` in the terminal before `mvn test`. The test suite writes synthetic records; use a new test database for each run. See [test results](docs/TEST_STATUS.md) and the [QA report](docs/QA_REPORT.md).

Import [Postman collection](postman/MedChain.postman_collection.json). Set its local email/password variables; do not save or export credentials. Request CSRF token, login, refresh CSRF, then exercise API endpoints. The collection creates fictional sample records and generates receipt/report dates dynamically; use a disposable database. Postman must keep its session cookie.

## Independent review and release

See [Reviewer and release guide](docs/REVIEWER_AND_RELEASE.md) for the isolated review profile, account setup, environment separation, and local Git release-candidate bundle. Import [reviewer Postman collection](postman/MedChain-Reviewer.postman_collection.json) to check read-only access with real sessions and CSRF. Never give reviewers admin or database credentials.

## Project structure

```text
medchain/
  backend/
    pom.xml
    src/main/java/com/medchain/
      auth/              account entity, registration, security
      common/            database helpers and error handling
      inventory/         medicine catalogue and inventory queries
      supplier/          suppliers and receiving
      billing/           FEFO, checkout and invoice PDFs
      report/            dashboard and reports
    src/main/resources/
      application.properties
      db/migration/V1__initial_schema.sql
    src/test/            integration and unit tests
  frontend/
    src/                 React pages, components, API client and styling
    package.json
    package-lock.json
  database/create-database.sql
  docs/
  postman/
  scripts/               Windows launch helpers
  .github/workflows/ci.yml
  .env.example
  .gitignore
```

See [architecture and ER diagram](docs/ARCHITECTURE.md) and [API guide](docs/API.md).

## Screenshots

After running the first demonstration, capture your own dashboard, inventory and billing screenshots. Browser capture was blocked in the build environment, so placeholder screenshots have not been included.

## GitHub upload

To preserve the included Git history, use the bundle restoration instructions in the reviewer and release guide instead of initializing a new repository. For a source-only import, create an **empty** GitHub repository named `medchain` (prefer private while reviewing the project). Do not initialize it with a README or license since this folder has a README already. In VS Code's terminal at the project root:

```powershell
git init
git add .
git status
git commit -m "feat: implement MedChain pharmacy MVP"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/medchain.git
git push -u origin main
```

Review git status before committing. If Git prompts for identity, configure your own name and email with git config user.name and git config user.email. Authenticate through Git Credential Manager when prompted. Never commit local database credentials, environment secrets, node_modules, target, or dist. Alternatively, open the folder in GitHub Desktop, choose Add Local Repository, create the repository if prompted, commit and Publish repository.

## Limitations and next steps

This is a demonstration MVP, not a certified pharmacy/clinical or tax-compliance product. Tax rates are configurable and prices exclude tax; manually recorded cash/UPI/card transactions are not gateway integrations. An expired batch is conservatively blocked on its expiry date. Prescription-required items are blocked from ordinary billing; there is no diagnosis or dispensing authorization. No automatic therapy recommendations. Returns/refunds, physical stock disposal/adjustments, password reset, doctor appointments, prescriptions, demand forecasting, multi-store support, pagination at scale, distributed rate limiting, backups, production HTTPS/deployment and a real-store regulatory review are future milestones. PDF standard fonts are Latin-only (unsupported glyphs are replaced); the invoice PDF is an operational record, not a certified tax invoice. See test report for verified and unverified workflows.

## Troubleshooting

- **mvn not recognized / release 21 not supported:** install Maven and JDK 21, set JAVA_HOME and add Maven bin and Java bin to PATH; reopen VS Code.
- **Access denied for user / communications link failure:** verify the MySQL service, port, schema and schema privileges; re-run backend helper.
- **Flyway migration failure:** inspect backend log; don't change applied migrations or manually create tables.
- **Port 8080 or 5173 in use:** stop the conflicting local application; keep API proxy target and backend port consistent.
- **403 security error:** reload the site, sign in again, and keep the same localhost address; protected operations require valid session and CSRF token.
- **No supplier or medicine options:** create the catalogue and supplier records before receiving inventory.

Built for academic demonstration and software engineering learning.
