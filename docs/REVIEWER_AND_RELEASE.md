# Independent review and release control

## Review-only environment (Windows)
1. Start MySQL. Execute `database/create-review-database.sql` as the DBA; create `medchain_review_app@localhost` with a unique strong password and grant privileges for only `medchain_review.*`.
2. Stop any dev backend. In PowerShell from the source root:
   ```powershell
   powershell.exe -ExecutionPolicy Bypass -File .\scripts\start-backend.ps1 -Profile review
   ```
   Enter database credentials, admin identity/password, and the reviewer identity/password at the secure prompts. No default password is supplied. On an existing database, supply the original admin email; bootstrap does not overwrite existing passwords.
3. In another terminal run `powershell.exe -ExecutionPolicy Bypass -File .\scripts\start-frontend.ps1`. At http://localhost:5173, the operator creates fictional medicines, suppliers, receipts and invoices, then signs out.
4. Give the reviewer only their own application credentials over a private channel. Do not share administrator/DB passwords or database access. Login as reviewer. Read dashboard, catalogue/batches/ledger, suppliers, purchases, invoices/PDFs and reports. There is no billing write UI, team page or settings. The server independently rejects mutations even with valid session + CSRF.
5. For remote review do not expose the Vite development server directly to the internet. Set up an HTTPS host and a separate synthetic review environment with limited network access; production hosting has not been verified. Reviewer should not have GitHub write access. Review credentials are allowed only in the review and QA profiles. For later account revocation, shut down the review instance or have a trusted DBA deactivate the account and invalidate sessions; an account lifecycle UI is outside this MVP.

Reviewer access includes synthetic invoice customer names and supplier contact fields. **Never copy real pharmacy/customer data into review or QA.** Reviewer is a read-only application role, not a MySQL account; grant no access to service credentials or the DB port.

## Environment separation
| Profile | Database | DB login | Reviewer |
| --- | --- | --- | --- |
| dev (default) | medchain | medchain_app | Disabled |
| qa | medchain-test (in-memory H2) or medchain_test (fresh MySQL) | sa (empty H2 only) or medchain_test_app | Enabled |
| review | medchain_review | medchain_review_app | Enabled |
| prod | medchain_prod | medchain_prod_app, separate medchain_prod_migrator | Disabled |

The startup guard rejects wrong database names/accounts and alternate Flyway URLs. The external test harness refuses a non-empty test schema. Use separate databases, passwords, machine/network permissions; keep production credentials out of QA environments entirely. Schema-scoped grants and production-only cookie security are specified; MySQL privileges and HTTPS production deployment must be verified before a real release. Audit logs are application append-only; a privileged DBA can still modify them, so they are not cryptographically tamper-proof. The admin-only audit API shows operation/actor/time/entity, up to the latest 500 records.

## Release candidate and branch protection
The included Git bundle contains a local baseline, QA hardening commits and `release/v1.1-rc1`. It is a **candidate**, not the final approved release. Preserve history by restoring the bundle:

```powershell
git clone -b release/v1.1-rc1 medchain-release.bundle medchain-git
cd medchain-git
git log --oneline --all
```

Create a private, empty repository under your authorised GitHub account. Then:
```powershell
git branch main origin/main
git remote set-url origin https://github.com/YOUR_USERNAME/medchain.git
git push -u origin main
git push -u origin release/v1.1-rc1
```
Push the QA branch as needed; before merging changes, enable GitHub branch rules/ruleset for `release/*`: require pull requests, at least one independent approving maintainer, dismiss stale approvals, require successful backend-h2, backend-mysql and frontend checks, block force-push/deletion, restrict push/merge to authorised maintainers and avoid bypass. Check your GitHub plan supports rules for your chosen repository visibility; if not, use an eligible repository/plan before claiming enforcement. Do not provide QA reviewers with write/administrative access. Use branch protection test with an unauthorised contributor in a separate test repository. The remote was not created or protected here; rules must be verified by the repo owner.

Only after the critical checks pass on real MySQL, a fresh Windows setup, live browser and Postman, and independent sign-off, promote the candidate to the stable release/tag. Keep real credentials, local env files, test database dumps and generated output out of Git.

## Repeat the automated live HTTP smoke test
After running `mvn clean verify` in backend and `npm ci` in frontend, stop all existing development or review servers. From the source root, with Java 21 and Python 3 available:
```powershell
python scripts/live-qa.py
```
This optional QA script creates a fresh in-memory H2 instance with generated disposable credentials, starts Vite and Tomcat only on localhost ports 5173 and 8080, runs operator and reviewer HTTP workflows, and stops them. It needs the clean Maven test classpath file and refuses occupied ports. It does not use development/review/production MySQL. It prints a temporary evidence folder. Optional browser testing requires `python -m pip install playwright` and `python -m playwright install chromium`; full browser acceptance remains separate. If browser dependencies are absent the browser case is explicitly NOT RUN.

The package integrity helper is `python scripts/check-release.py` on tracked source, or `python scripts/check-release.py PATH_TO_ZIP` for an extracted release archive. This is a limited secret-pattern and archive-content check; review the entire Git history and run a dedicated secret scanner before publishing.
