# GamesUP — Test Plan

**Application:** GamesUP back end (REST API), version 0.0.1-SNAPSHOT
**Plan version:** 1.0 — 2026-12-04
**Author:** Pauline Havez

## 1. Introduction

GamesUP is a game catalogue application exposed as a REST API (no front end). It lets visitors browse the catalogue (games, editions, categories, authors, publishers), lets clients sign up, log in, manage their profile, post reviews (notes) and place orders (purchases), and lets admins manage the catalogue, the stock, the users and the orders. The business needs are described in [businessNeeds.md](businessNeeds.md).

This plan describes why, what, how, when and by whom GamesUP is tested. It is the reference for the existing test suite (unit and integration tests) and for the tests still to write. It is a living document: update it when the scope, the stack or the tooling changes.

## 2. Scope

| Component | In scope? | What is tested |
|---|:---:|---|
| REST API (Spring Boot 3.3, Java 21) | ✅ | Controllers, services, business rules |
| Security (JWT, refresh tokens) | ✅ | Login, roles, access to own data |
| Database (MySQL 8, Flyway) | ✅ | Migrations, queries, constraints |
| Error handling | ✅ | Status codes, `ProblemDetail` bodies |
| Recommendation API (Python) | ❌ | See section 8 |
| Front end | ❌ | Not implemented and tested by back-end team |

## 3. Test objectives

- Every business feature listed in section 7 has at least one passing automated test, on the success path and on each error path (400, 401, 404, 409 as applicable).
- Every protected endpoint is tested for **401** (no token) and **403** (wrong role).
- A user can only read or change their own data through `/api/me/**`; another user's purchase or note answers **404**.
- No sensitive data (password, password hash, refresh token) appears in any API response.
- Business rules are enforced: unique email / EAN / SIRET / names, stock cannot go negative, a purchase cannot be paid without lines, cannot be delivered unpaid, cannot be changed once paid, catalogue items in use cannot be deleted.
- Line coverage of at least **80 %** on the service layer, measured by JaCoCo (see section 10).
- No regression: the full suite passes before every merge into `main`.

## 4. Test strategy

**Test levels**

- **Unit tests** — the majority. Fast, no Spring context, no database. They check business logic in services and the delegation and HTTP mapping of controllers.
- **Integration tests** — one per feature module. Full Spring context, MockMvc, real MySQL in a Testcontainers container, real Flyway migrations. They check what unit tests cannot: security filters, JSON serialisation, Bean Validation, status codes, SQL queries and constraints, transactions.
- **Manual exploratory tests** — on the running application (dev profile), with an HTTP client, before a release.

No end-to-end browser tests: there is no front end.

**Test pyramid.** Many unit tests, fewer integration tests, a few manual checks.

**Risk-based priority.** Tested first and most:

1. Authentication and authorisation (JWT, refresh token rotation, roles, data ownership).
2. Orders and stock (payment, delivery, stock decrease, insufficient stock).
3. User accounts (sign-up, unique email, anonymisation instead of deletion, role change).
4. Catalogue management (CRUD and deletion constraints).

**Regression rule.** Every fixed bug gets a test that reproduces it, written before the fix.

## 5. Entry criteria

- The code compiles and `./mvnw verify` passes on the working branch.
- The feature is implemented on a feature branch, and its business need is described in [businessNeeds.md](businessNeeds.md).
- Docker is available (required by Testcontainers for the integration tests).
- The test key pair (`src/test/resources/keys`) and the `test` profile are in place.

## 6. Exit criteria

- 100 % of automated tests pass (`./mvnw verify`).
- No known Blocking or Critical defect left unfixed (see the severity scale below).
- JaCoCo line coverage ≥ 80 % on each service class (checked by `./mvnw verify`).
- Every in-scope feature in section 7 has at least one passing unit test and one passing integration test.
- Every protected endpoint has a 401 and a 403 test.
- The manual exploratory checks of section 9 have been run on the dev profile.

**Severity scale**

This scale is used only for the exit criterion above: a defect found by a failing test or a manual check is rated with it. Blocking and Critical defects are fixed before a release; Major and Minor defects can wait for a later version.

| Severity | Meaning | Example |
|---|---|---|
| Blocking | Core feature unusable, no workaround | The application does not start; login fails |
| Critical | Security or data issue | A client reads another user's order; stock goes negative |
| Major | Feature wrong, workaround exists | Wrong status code returned |
| Minor | Low impact | Inconsistent field name in a response |

## 7. Features to be tested

Unless stated otherwise, every feature is tested at two levels: **unit** (`<Class>Test`) and **integration** (`<Feature>IntegrationTest`). All features below already have tests, except F10.

**Client features**

| ID | Feature | Need | Priority | Tested in |
|---|---|---|---|---|
| F01 | Sign up | CL-01 | High | `User…` |
| F02 | Log in, refresh token, log out | CL-02 | High | `Auth…`, `RefreshTokenServiceTest`, `JwtServiceTest` |
| F03 | View, update, delete own profile | CL-03 | High | `MyProfile…` |
| F04 | Browse the catalogue | CL-04 | High | `Game…`, `Edition…`, `Category…`, `Author…`, `Publisher…` |
| F05 | Post, update, delete own review | CL-05 | High | `Note…`, `MyNoteControllerTest` |
| F06 | Read reviews of a game or a user | CL-05 | Medium | `Note…` |
| F07 | Place an order and manage its lines | CL-06 | High | `Purchase…`, `MyPurchaseControllerTest` |
| F08 | Manage a wishlist | CL-07 | Medium | **Not implemented — tests TBD** |

**Admin features**

| ID | Feature | Need | Priority | Tested in |
|---|---|---|---|---|
| F09 | Manage games and editions | AD-01 | High | `Game…`, `Edition…` |
| F10 | Manage categories, authors, publishers | AD-01 | Medium | `Category…`, `Author…`, `Publisher…` |
| F11 | Manage stock | AD-01 | High | `Stock…` |
| F12 | List and update users, change a role | AD-02 | High | `User…` |
| F13 | Delete a user (anonymisation) | AD-03 | High | `User…` |
| F14 | List orders | AD-04 | High | `Purchase…` |
| F15 | Pay and deliver an order | AD-04 | High | `Purchase…` |
| F16 | Moderate reviews | — | Medium | `Note…` |

**Cross-cutting features**

| ID | Feature | Need | Priority | Tested in |
|---|---|---|---|---|
| F17 | Access rules by role (CLIENT / ADMIN) | §2.3 | High | All `…IntegrationTest` |
| F18 | Error responses without internal details | §4.1 | High | All `…IntegrationTest` |
| F19 | No sensitive data in responses | §4.1 | High | `User…`, `Auth…` |
| F20 | Database schema (Flyway + Hibernate validation) | — | High | `GamesUpApplicationTests` |

`User…` means `UserServiceTest`, `UserControllerTest` and `UserIntegrationTest` (same for the other names).

**Business rules checked per feature**

- **F01, F12** — the email is unique (409).
- **F02** — wrong credentials give 401; a refresh token can be used only once (rotation); the new access token carries the current role.
- **F03, F05, F07** — another user's note or purchase answers 404.
- **F07, F15** — an order needs at least one line to be paid; it cannot be changed once paid; it cannot be delivered unpaid; paying decreases the stock, and an insufficient stock gives 409.
- **F09** — the EAN is unique; a game or an edition that has orders cannot be deleted.
- **F10** — category and publisher names and the SIRET number are unique; a category with games or a publisher with editions cannot be deleted.
- **F11** — one stock per edition.
- **F13** — the user is anonymised, not deleted, so their orders are kept.

## 8. Features not to be tested

| Item | Reason |
|---|---|
| Recommendation API (Python, RE-01, RE-02) | Separate application; needs its own plan |
| Wishlist (CL-07) | Not implemented yet; tests will come with the code |
| Performance and load | No production-like environment |
| Penetration testing | Requires dedicated expertise |
| HTTPS / TLS | Handled by the deployment, not by the application |
| GDPR notice and retention periods | Not implemented in the code |
| Spring and Hibernate internals | Tested by their maintainers |
| Getters, setters, records without logic | No behaviour to check |

## 9. Methodology

**Test structure.** Every automated test follows **Arrange / Act / Assert**:

- Arrange: prepare the data (`TestDataFactory`, `IntegrationTestDataFactory`) and the mocks.
- Act: call the method or the endpoint under test, once.
- Assert: check the result and the side effects (repository calls, database state, response body and status).

One behaviour per test. Naming:

- Test classes: `<Class>Test` for unit tests, `<Feature>IntegrationTest` for integration tests, in the same package as the class under test.
- Test methods: `method_behaviour_condition`, without a `test` prefix (e.g. `create_throwsEmailAlreadyUsedException_whenEmailExists`).

**Test levels**

| Level | Tools | What it checks |
|---|---|---|
| Unit | JUnit 5, Mockito, AssertJ | Business logic of one class, with mocks |
| Integration | Spring Boot Test, MockMvc, Testcontainers (MySQL) | One endpoint through all the layers, down to the database |
| Manual | HTTP client (Postman, Bruno, `curl`) | Main journeys on the running application |

- **Unit** targets: services, controllers as plain classes, `JwtService`, `RefreshTokenService`, `DatabaseUserDetailsService`.
- **Integration** targets: every controller, with real security filters, JSON, validation, status codes and SQL constraints.
- **Manual** journeys (dev profile, dev admin account): sign up → log in → order → pay → deliver; admin catalogue management.

**Controller unit tests: what they do not check**

In unit tests, the controller is called as a plain Java class, without any Spring context. Some behaviours are not covered there on purpose, because Spring runs them around the controller, not the controller itself:

- request validation (`@Valid` → 400);
- translation of exceptions into 404 / 409 by the `GlobalExceptionHandler`;
- access rules of `SecurityConfiguration` (401 / 403);
- JSON serialisation.

Calling the method directly skips them, so a unit test could only pretend to check them. They are tested by the integration tests, which run the full Spring stack.

**Integration test rules**

- `@IntegrationTest`: full context, `test` profile, MySQL container, each test in a transaction rolled back at the end.
- Nothing is mocked: real security filters, real tokens signed with the test key pair, real database.
- Each endpoint is tested at least for:

| Case | Expected status |
|---|---|
| Success | 200, 201 or 204 |
| Invalid body | 400 |
| No token | 401 |
| Wrong role | 403 |
| Resource not found | 404 |
| Conflict or business rule broken | 409 (when applicable) |

## 10. Automation

| Command | What it does |
|---|---|
| `./mvnw test` | Runs the unit and integration tests (Docker required) |
| `./mvnw verify` | Runs the tests, writes the coverage report and checks the coverage threshold |

Manual tests are not automated; they are run before a release.

Tests compile with the project JDK and run on Java 21 (Mockito does not support Java 25 yet).

**Test coverage (JaCoCo)**

The `jacoco-maven-plugin` is configured in `pom.xml`:

- the JaCoCo agent records the coverage while the tests run;
- on `verify`, the HTML report is written to `gamesUP/target/site/jacoco/index.html`;
- on `verify`, the build fails if a service class (`*Service`) has less than **80 %** of its lines covered. The threshold is the `jacoco.service-line-coverage.minimum` property.

Coverage on 2026-12-04: 93.8 % of all lines; every service class is at 100 %, except `RefreshTokenService` (93.8 %).

Coverage is an indicator, not a goal: a covered line is not a checked line. Reviews check what the tests assert.

**To set up**

- **CI (GitHub Actions)**: a workflow that runs `./mvnw verify` on Java 21 on every push and every pull request, and publishes the JaCoCo report.
- **Branch protection on `main`**: a pull request cannot be merged if the CI fails.

Until the CI is set up, `./mvnw verify` is run locally before opening each pull request.

## 11. Test environments

| Environment | Database | Used for |
|---|---|---|
| Local, unit tests | None (mocks) | Unit tests |
| Local, integration tests | MySQL container (Testcontainers) | Integration tests |
| CI (to set up) | MySQL container (Testcontainers) | Full suite on each push and pull request |
| Local, dev profile | Local MySQL | Manual tests |

- Integration tests use the `test` profile: Flyway builds the schema, `IntegrationTestDataFactory` inserts the data, and each test is rolled back.
- The dev profile loads a dev-only admin account (`db/dev`), never used in production.
- No production data and no production secret are used in tests: the test JWT key pair protects nothing.
- Versions: Java 21, Spring Boot 3.3.4, MySQL 8, Testcontainers 1.21.4.

## 12. Stakeholders and responsibilities

The project has a single person, Pauline Havez, who holds every role:

- **Developer** — writes the unit and integration tests with the code, fixes defects, keeps the suite green.
- **Tester** — runs the manual checks and validates features against [businessNeeds.md](businessNeeds.md).
- **Test plan owner** — keeps this plan up to date and tracks the exit criteria.

## 13. Test schedule

No fixed dates yet (TBD). Testing follows the development lifecycle:

| When | What |
|---|---|
| While coding a feature | Write its unit and integration tests |
| Before opening a pull request | `./mvnw verify` passes |
| Before merging into `main` | Review the tests against sections 3 and 9 |
| Before a release | Full regression run, manual checks, exit criteria (section 6) |

## 14. Deliverables

- This test plan (`doc/testPlan.md`).
- Automated test code in `gamesUP/src/test/java`.
- JaCoCo coverage report (`gamesUP/target/site/jacoco/index.html`).
- Test execution reports: Maven Surefire reports, then CI results.
- Manual exploratory checklist and its results.

## 15. Risks and mitigations

| Risk | Mitigation |
|---|---|
| No one else reviews the tests | Apply the section 9 checklist at each pull request |
| Docker unavailable | Unit tests still run without Docker |
| Wrong JDK breaks Mockito | Run the tests on Java 21 |
| No CI: a failing test reaches `main` | Set up the CI (section 10); until then, run `./mvnw verify` locally |
| Slow integration suite | One shared Spring context and one MySQL container |
| Flaky tests | No dependency on order, date or network; rollback after each test |
