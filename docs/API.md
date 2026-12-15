# REST API

Base: `http://localhost:8080/api`. Session cookie via login; all non-GET requests require the CSRF token returned by GET /auth/csrf. Refresh the token after login. Invalid data returns 400, unauthorized 401, forbidden 403, missing records 404, conflicts 409. Errors use {"message":"..."}.

| Method | Path | Purpose |
|---|---|---|
| GET | /auth/csrf | Retrieve token and header |
| POST | /auth/login | Authenticate email/password |
| GET | /auth/me | Current profile |
| POST | /auth/logout | End session |
| GET, POST | /admin/users | List/register team (admin only) |
| GET, POST | /medicines | List active/create medicine |
| PUT, DELETE | /medicines/{id} | Update/archive; physical stock must be zero for archive |
| GET | /batches | Batch state and qty |
| GET | /inventory/transactions | Latest 200 ledger records |
| GET, POST | /suppliers | List/create supplier |
| PUT | /suppliers/{id} | Update supplier |
| GET, POST | /purchases | List/receive purchases |
| POST | /billing/quote | Server-calculated FEFO preview |
| GET, POST | /invoices | Latest 500 invoices / atomic checkout |
| GET | /invoices/{id} | Invoice and lines |
| GET | /invoices/{id}/pdf | Printable PDF |
| GET | /dashboard | Summary metrics |
| GET | /reports?from=YYYY-MM-DD&to=YYYY-MM-DD | Sales range and current inventory |

See `postman/MedChain.postman_collection.json` for example input payloads. Business money amounts use BigDecimal and are rounded to two decimal places per allocation line; checkout requires expectedTotal from quote.
