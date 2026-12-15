# QA status - 15 December 2026

**RELEASE HOLD / Candidate only.**

65 documented scenarios; 56 PASS, 0 FAIL, 9 NOT RUN. Separately, 16 Java test methods and 8 frontend test methods passed in the executed suites. Scenarios and methods are not one-to-one.

- Spring Boot and Flyway: H2 integration and Java unit/helper tests passed.
- Frontend: Node + RTL/Vitest passed; production build generated.
- Live HTTP: H2 + Tomcat + Vite proxy passed operator and reviewer checks.
- npm audit: 0 known advisories returned by registry for the installed dependency graph.
- Native MySQL, browser, Windows, Postman, production security, remote branch enforcement: NOT RUN.
- Functional cancellation and return: not implemented, NOT RUN.

See [detailed report](QA_REPORT.md), [reviewer and release instructions](REVIEWER_AND_RELEASE.md) and [evidence](evidence/).
