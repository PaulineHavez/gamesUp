# GamesUP API

REST API for the GamesUP game catalogue (Spring Boot 3.3, Java 21, MySQL, Flyway, JWT).

## Prerequisites

| Tool | Version | Used for |
|---|---|---|
| JDK | 21 | Building and running the app and the tests |
| MySQL | 8 | Database of the running app |
| Docker | any recent version | Integration tests (Testcontainers starts a MySQL container) |
| OpenSSL | any | Generating the local JWT keys (once) |

Maven does not need to be installed: the project ships the Maven wrapper (`mvnw`).

> **Use Java 21.** Mockito does not support Java 25 yet: with a newer JDK the tests fail with Mockito errors.
> If several JDKs are installed, set `JAVA_HOME` before running Maven:
>
> ```bash
> export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
> ```

All commands below are run from this folder (`gamesUP/`). If `./mvnw` answers "Permission denied", run `chmod +x mvnw` once (or call it with `bash ./mvnw`).

## Start the application

### 1. Create the database

The app connects to `jdbc:mysql://localhost:3306/GamesUP` as `root` with an empty password (see `application.properties`). Create the database once:

```sql
CREATE DATABASE GamesUP;
```

Set the `MYSQL_HOST` environment variable to use a MySQL server that is not on `localhost`.

You do not create any table yourself: on startup, Flyway applies the migrations in `src/main/resources/db/migration`, then Hibernate checks that the entities match the schema (`ddl-auto=validate`).

### 2. Generate the JWT keys (once)

The access tokens are signed with an RSA key pair. In the `dev` profile, the keys are read from `~/.gamesup/keys`, outside the repository:

```bash
mkdir -p ~/.gamesup/keys
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out ~/.gamesup/keys/jwt-private.pem
openssl rsa -in ~/.gamesup/keys/jwt-private.pem -pubout -out ~/.gamesup/keys/jwt-public.pem
```

Never commit the private key.

### 3. Run the app with the `dev` profile

**Always start the app with the `dev` profile.** It sets the local key paths and adds the development data (`db/dev`). If the app is started once with `dev` and then without it, Flyway stops with *"Detected applied migration not resolved locally: insert dev admin"*.

From the command line:

```bash
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
```

From VS Code: open the **Run and Debug** view and start the **Spring Boot-GamesUpApplication&lt;gamesUP&gt;** configuration (`.vscode/launch.json`), which already sets `SPRING_PROFILES_ACTIVE=dev`. The "Run" link above `main` does not use this configuration.

The startup log must show `The following 1 profile is active: "dev"`. The API listens on <http://localhost:8080>.

### 4. Log in

The `dev` profile creates an admin account: `admin@gamesup.com` / `admin12345`.

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email": "admin@gamesup.com", "password": "admin12345"}'
```

The response contains an access token (valid 15 minutes). Send it on every protected request:

```bash
curl http://localhost:8080/api/purchases -H "Authorization: Bearer <token>"
```

The login also sets a refresh token cookie, exchanged for a new access token with `POST /api/auth/refresh`.

## Run the tests

**Docker must be running**: the integration tests start a MySQL container with Testcontainers and build the schema with the real Flyway migrations. They do not use your local database. The tests use their own JWT keys (`src/test/resources/keys`), so no setup is needed.

| Command | What it does |
|---|---|
| `./mvnw test` | Runs all the tests (unit and integration) |
| `./mvnw test -Dtest=PurchaseServiceTest` | Runs one test class |
| `./mvnw test -Dtest=PurchaseServiceTest#create*` | Runs the methods of a class whose name matches a pattern |
| `./mvnw test -Dtest='*IntegrationTest'` | Runs only the integration tests |
| `./mvnw verify` | Runs the tests, writes the coverage report and checks the coverage threshold |

The test types:

- **Unit tests** (`*ServiceTest`, `*ControllerTest`, …): JUnit 5 and Mockito, no Spring context, no database.
- **Integration tests** (`*IntegrationTest`): `@SpringBootTest` + MockMvc, the controller, the service and the database are real (MySQL in Docker), nothing is mocked.

### Test coverage

`./mvnw verify` writes the JaCoCo report to `target/site/jacoco/index.html`. The build fails if a service class (`*Service`) has less than 80 % of its lines covered (property `jacoco.service-line-coverage.minimum` in `pom.xml`).

## Documentation

The project documentation is in [`../doc`](../doc): business needs, class diagram, test plan, SOLID principles and recommendation system.
