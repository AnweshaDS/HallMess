# HallMess - Hostel Meal Management System

HallMess digitizes the dining system of a student hall or hostel. Residents choose which meals they will eat before a cutoff time, the mess manager cooks to real counts, dining staff verify each meal with a one-time QR token, and monthly bills are generated from actual usage.

Live demo: https://hallmess.onrender.com (free hosting, so the first request after a quiet period can take about a minute while the service wakes up). API documentation: `/swagger-ui.html`.

Course project for CSE 3220 Software Engineering Lab. Team of three, built with Java and Spring Boot.

## Contents

1. [What the system does](#1-what-the-system-does)
2. [Technology stack](#2-technology-stack)
3. [Architecture](#3-architecture)
4. [Database design](#4-database-design)
5. [REST API](#5-rest-api)
6. [Security](#6-security)
7. [Design patterns](#7-design-patterns)
8. [Testing](#8-testing)
9. [Run it locally](#9-run-it-locally)
10. [CI/CD and Git workflow](#10-cicd-and-git-workflow)
11. [Deployment](#11-deployment)
12. [Monitoring](#12-monitoring)
13. [Project structure](#13-project-structure)
14. [Team](#14-team)
15. [Known limitations and roadmap](#15-known-limitations-and-roadmap)

## 1. What the system does

The four core requirements of the project:

1. **Meal opt-in with a cutoff.** Residents opt in or out of daily meals before a cutoff time. The mess manager sees the expected meal counts and plans the cooking from them.
2. **One-time QR tokens.** Each meal is verified with a one-time QR token that dining staff scan. A token cannot be used twice, and guests get their own separate tokens.
3. **Automatic monthly bills.** Bills are generated from actual meal usage, guest meals and fixed charges, adjusted for meal-off periods.
4. **Role-based access.** Four roles (resident, mess manager, dining staff, hall admin), each with its own permissions.

### Roles

| Role | What the role can do |
|---|---|
| RESIDENT | Registers an account, opts in or out of meals, sets meal-off periods, views own tokens and QR codes, buys guest tokens, views own bills |
| MANAGER | Manages menu items and meals, sees expected counts and the waste report, exports reports as CSV or PDF |
| STAFF | Scans QR codes at the counter and sees whether the token is accepted or why it was rejected |
| ADMIN | Creates manager, staff and admin accounts, manages users and fixed charges, generates bills |

### How a meal token works

1. A resident opts in to a meal before its cutoff. The system issues one token for that selection.
2. If the resident opts out again before the cutoff, the token is revoked. Opting in again brings the same token back with a fresh code, so the old QR code stops working.
3. On the meal day the resident shows the QR code on the token page.
4. Staff scan the code. The server changes the token from ISSUED to USED in a single conditional database update, so two simultaneous scans of the same code can never both succeed.
5. The scanner shows one of these outcomes: VALID, ALREADY_USED, REVOKED, EXPIRED, NOT_TODAY or NOT_FOUND.
6. Only tokens that were scanned (USED) are billed. The waste report compares opted-in meals with scanned meals.

Guest tokens work the same way. A resident buys one for an open meal before its cutoff, and the guest meal is charged at the price stored on the token.

## 2. Technology stack

| Area | Technology |
|---|---|
| Language and framework | Java 25, Spring Boot 4.2.0 (Spring Framework 7) |
| Build | Maven (wrapper included) |
| Database | PostgreSQL 16 (Neon in production), Spring Data JPA and Hibernate |
| Security | Spring Security 7, JWT bearer tokens (OAuth2 resource server), BCrypt password hashing |
| API documentation | springdoc OpenAPI 3.0.3 (Swagger UI) |
| QR codes | ZXing 3.5.3 |
| PDF export | OpenPDF 3.0.5 |
| Frontend | Plain HTML, CSS and JavaScript served by Spring Boot (no separate frontend host) |
| Testing | JUnit 5, Mockito, AssertJ, MockMvc, Testcontainers (PostgreSQL) |
| Containers | Docker (multi-stage image), Docker Compose |
| Monitoring | Spring Boot Actuator, Micrometer, Prometheus, Grafana |
| CI/CD | GitHub Actions |
| Hosting | Render (application), Neon (database) |

## 3. Architecture

HallMess is a single Spring Boot application. It serves the REST API and the static pages from the same jar, so there is only one thing to deploy.

```mermaid
flowchart LR
    Browser["Browser<br/>static pages + api.js"] -->|"HTTPS + JWT"| App
    subgraph App["Spring Boot application"]
        Controllers --> Services --> Repositories
    end
    Repositories --> DB[("PostgreSQL")]
    Prometheus -->|"scrapes /actuator/prometheus"| App
    Grafana --> Prometheus
    GitHub["GitHub Actions"] -->|"deploy hook"| Render["Render"]
    Render --> App
```

The code is organized by feature. Every feature has the same layers: a controller (HTTP and role rules), a service (business logic), a repository (database access) and DTOs (what goes in and out of the API, so entities and password hashes are never exposed).

Shared conventions:

- Errors always use one JSON format: `{timestamp, status, error, message, path}`.
- All time checks use an injected `java.time.Clock` set to the Asia/Dhaka time zone, so cutoffs behave the same on every host and tests can fix the time.
- All configuration comes from environment variables. No secrets are stored in the repository.

## 4. Database design

```mermaid
erDiagram
    USER }o--o{ ROLE : has
    USER ||--o| RESIDENT : "has profile"
    MEAL }o--o{ MENU_ITEM : includes
    MEAL ||--o{ MEAL_SELECTION : "chosen in"
    MEAL_SELECTION ||--o| MEAL_TOKEN : issues
    MEAL ||--o{ GUEST_TOKEN : "bought for"
    RESIDENT ||--o{ MEAL_SELECTION : "makes (resident_id)"
    RESIDENT ||--o{ MEAL_OFF_PERIOD : "sets (resident_id)"
    RESIDENT ||--o{ GUEST_TOKEN : "buys (resident_id)"
    RESIDENT ||--o{ BILL : receives
    BILL ||--o{ BILL_ITEM : contains
    BILL ||--o{ PAYMENT : "paid by"

    USER {
        long id
        string fullName
        string email
        boolean enabled
    }
    ROLE {
        long id
        string name
    }
    RESIDENT {
        long id
        string studentId
        string roomNo
        string hallName
        boolean active
    }
    MENU_ITEM {
        long id
        string name
        string description
        string category
    }
    MEAL {
        long id
        date mealDate
        string type
        decimal price
        datetime cutoffTime
        string status
    }
    MEAL_SELECTION {
        long id
        long residentId
        string status
        datetime updatedAt
    }
    MEAL_OFF_PERIOD {
        long id
        long residentId
        date startDate
        date endDate
    }
    MEAL_TOKEN {
        long id
        string code
        string status
        datetime issuedAt
        datetime usedAt
        long scannedByUserId
    }
    GUEST_TOKEN {
        long id
        long residentId
        string guestName
        string code
        string status
        decimal price
        datetime createdAt
        datetime usedAt
        long scannedByUserId
    }
    FIXED_CHARGE {
        long id
        string name
        decimal amount
        boolean active
    }
    BILL {
        long id
        string billingMonth
        decimal totalAmount
        string status
    }
    BILL_ITEM {
        long id
        string type
        string description
        decimal amount
    }
    PAYMENT {
        long id
        decimal amount
        string method
        string reference
    }
```

Notes:

- Relationships shown as `(resident_id)` store the resident's id as a plain column, so the feature packages stay independent of each other.
- A selection is unique per resident and meal. A meal is unique per date and type. A token code is unique across the table.
- The BILL, BILL_ITEM and PAYMENT tables belong to the billing module, which is still in progress. Their fields may change when it is merged.
- A JWT blacklist table stores logged-out tokens until they expire.
- Tables are created and updated by Hibernate (`ddl-auto: update`). There are no migration files.

## 5. REST API

The always up-to-date, interactive list of endpoints is the Swagger UI at `/swagger-ui.html`. A summary:

| Area | Endpoints | Who |
|---|---|---|
| Authentication | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout` | Public (logout needs a token) |
| Users | `POST /api/admin/users`, `GET /api/admin/users`, `GET/PUT/DELETE /api/admin/users/{id}`, `PUT /api/admin/users/{id}/roles` | ADMIN |
| Resident profile | `GET/PUT /api/residents/me` | RESIDENT |
| Fixed charges | `GET/POST /api/admin/fixed-charges`, `GET/PUT/DELETE /api/admin/fixed-charges/{id}` | ADMIN |
| Menu items | `/api/menu-items` (create, list, read, update, delete) | Writes: MANAGER. Reads: any logged-in user |
| Meals | `POST /api/meals`, `GET /api/meals?date=` (or `from` and `to`), `GET/PUT/DELETE /api/meals/{id}` | Writes: MANAGER. Reads: any logged-in user |
| Meal selection | `PUT /api/meals/{mealId}/selection`, `GET /api/selections/me` | RESIDENT |
| Meal-off periods | Create, list, update and delete the resident's own periods | RESIDENT |
| Reports | Expected counts per meal, `GET /api/manager/reports/waste`, `GET /api/manager/reports/waste/export?month=YYYY-MM&format=csv\|pdf` | MANAGER or ADMIN |
| Resident tokens | `GET /api/tokens/me?date=YYYY-MM-DD`, `GET /api/tokens/{id}/qr` (PNG) | RESIDENT |
| Guest tokens | `POST /api/guest-tokens`, `GET /api/guest-tokens/me`, `GET /api/guest-tokens/{id}/qr` | RESIDENT |
| Staff scan | `POST /api/staff/tokens/validate` with `{"code": "..."}` | STAFF |
| Billing and payments | Generate monthly bills, view own bills, pay a bill | In progress |

HTTP status codes: 201 for creation, 204 for deletion, 400 for validation errors, 401 for a missing or invalid token, 403 for a wrong role, 404 for a missing record, 409 for conflicts such as a passed cutoff, a duplicate or an already used token.

Every business outcome of a staff scan (accepted or rejected) is returned as HTTP 200 with an `outcome` field, so the scanner screen can always show the reason.

## 6. Security

- **Authentication:** register, log in and log out with JWT bearer tokens. The token is sent in the `Authorization: Bearer ...` header. Logging out adds the token to a blacklist, so it stops working immediately.
- **Password hashing:** passwords are hashed with BCrypt. Hashes are never returned by the API.
- **Authorization:** roles are enforced on the server with `@PreAuthorize` (method security). Residents can only reach their own data: the resident is taken from the login token, never from a request parameter, and a resident opening another resident's QR code gets a 404.
- **Stateless API:** there are no sessions or cookies, so CSRF protection does not apply.
- **Public paths:** only login, register, the health check, Swagger, and the static pages. Everything else requires a valid token.
- **Secrets:** the JWT secret, database credentials and the seeded admin account come from environment variables. `.env` is git-ignored and only `.env.example` with placeholders is committed.
- **Front end:** pages insert server text with `textContent`, never `innerHTML`, so user input such as a guest name cannot inject scripts.
- **Production hardening:** on the live site only the health endpoint is exposed from Actuator.

## 7. Design patterns

Patterns are used where they solve a real problem, not for decoration.

### Factory (token creation)

`TokenFactory` is the single place that knows how to build a meal token or a guest token: initial status, unique random code, timestamp from the injected clock, price copied from the meal. Services never construct tokens by hand, so the creation rules cannot drift apart between resident and guest tokens, they are easy to unit test, and a new token type means one new method in one place.

### Adapter (QR generation)

The application needs "turn this string into a QR image", but the ZXing library exposes its own classes (`QRCodeWriter`, `BitMatrix`, `MatrixToImageWriter`). The `QrGenerator` interface is the target the rest of the code depends on, and `ZxingQrGenerator` adapts ZXing to it. Changing the library only touches the adapter, and tests can use a fake generator without ZXing.

### Bridge (report export)

A report (`WasteReport`) and an export format (`CsvExporter`, `PdfExporter`) vary independently. The `Report` abstraction holds an `Exporter` implementation, so adding a new report or a new format is one new class instead of a class for every combination.

### Flyweight (menu items)

The same menu items ("Rice and chicken curry") appear in many meals. `MenuItemFlyweightFactory` keeps one shared, immutable representation per menu item and reuses it instead of creating a new copy for every meal in a response.

### Singleton (configuration)

Meal settings live in a single `MessConfig` bean. Spring creates exactly one instance and injects it everywhere, so all services read the same values and there is one global access point without a hand-written static singleton.

### Planned for the billing module

- **Proxy:** a protection and caching proxy around the bill service, so residents can only read their own bills and repeated reads can be cached.
- **Adapter (payments):** a `PaymentGateway` interface with an adapter around a mock payment provider, so a real provider can replace it without touching billing logic.

## 8. Testing

- **Unit tests** (JUnit 5, Mockito, AssertJ) cover the business logic: token factory, token service, scan validation with every outcome, the resident token service, the QR adapter, cutoff and meal-off rules, report calculations and exporters.
- **Integration tests** start the full application with a real PostgreSQL container (Testcontainers) and send requests through MockMvc with the Spring Security filter chain. They cover login and logout, role checks (401 and 403), the token flow, the scan-once rule, guest tokens, cutoff handling, and the opt-in flow that creates a token.
- All tests run in CI on every pull request.

Run them yourself:

```bash
./mvnw verify
```

Docker must be running, because the integration tests start a PostgreSQL container.

## 9. Run it locally

You need JDK 25 and Docker.

```bash
git clone https://github.com/AnweshaDS/HallMess
cd HallMess
cp .env.example .env
```

Edit `.env` and replace the placeholder values (see the table below), then:

```bash
docker compose up --build
```

The app listens on http://localhost:8080. Open http://localhost:8080/swagger-ui.html for the API. The seeded admin account is created on first start from `ADMIN_EMAIL` and `ADMIN_PASSWORD`.

To create staff and manager accounts, log in as the admin (`POST /api/auth/login`), then call `POST /api/admin/users` with a body such as `{"fullName":"Demo Staff","email":"staff@example.com","password":"a-strong-password","roles":["ROLE_STAFF"]}`. Residents register themselves with `POST /api/auth/register`.

Pages: `/token.html` (resident tokens and QR codes), `/guest.html` (guest tokens), `/scan.html` (staff scanner). The scanner uses the device camera, which needs HTTPS or localhost.

### Environment variables

| Variable | Purpose | Notes |
|---|---|---|
| `SPRING_DATASOURCE_URL` | JDBC URL of the database | Default points at a local PostgreSQL. Compose sets it for the container. |
| `DB_USER` | Database user | Default `hallmess` |
| `DB_PASSWORD` | Database password | Required |
| `JWT_SECRET` | Key used to sign tokens | Required, at least 32 characters |
| `JWT_EXPIRY_MINUTES` | Token lifetime | Compose default 60 |
| `ADMIN_EMAIL` | Seeded admin login | Required |
| `ADMIN_PASSWORD` | Seeded admin password | Required, at least 8 characters |
| `GRAFANA_ADMIN_PASSWORD` | Grafana admin password | Only for the monitoring profile |
| `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE` | Which Actuator endpoints are public | Default `health,info,prometheus`. Production uses `health`. |
| `DDL_AUTO` | Hibernate schema mode | Default `update` |
| `PORT` | HTTP port | Default 8080. Render sets it automatically. |
| `app.timezone` | Time zone for cutoffs and schedules | Default `Asia/Dhaka` |

## 10. CI/CD and Git workflow

### Pipeline (GitHub Actions)

`.github/workflows/ci.yml` has two jobs:

- **build-and-test** runs on every pull request and every push to `develop` and `main`. It sets up Java 25, runs `./mvnw -B verify` (all unit and integration tests) and uploads the test reports.
- **deploy** runs only on a push to `main` and only after build-and-test succeeds. It calls the Render deploy hook, which is stored as the repository secret `RENDER_DEPLOY_HOOK_URL`. Render's own auto-deploy is turned off, so this pipeline is the only thing that deploys.

### Branches and protection

- `main` is the deployed branch and `develop` is the integration branch. Work happens on `feature/...` branches.
- Both `main` and `develop` are protected with GitHub rulesets: changes must come through a pull request, at least one approval from another team member is required, the `build-and-test` check must pass, the branch must be up to date, force pushes and deletion are blocked, and there is no bypass list.
- Feature branches are merged into `develop` through pull requests. Releases from `develop` to `main` are separate pull requests merged with a merge commit.
- Commit messages follow a short convention such as `feat(token): ...`, `fix(...)`, `test(...)`, `build: ...`, `ci: ...`, `ops: ...`.

## 11. Deployment

- **Application:** a Render web service built from the repository `Dockerfile` (Free instance, Singapore region), health check on `/actuator/health`.
- **Database:** a Neon PostgreSQL project in Singapore, connected through environment variables. It has no expiry date on the free plan.
- **Docker image:** multi-stage build (Maven on a Java 25 JDK image, then a slim Java 25 JRE image), running as a non-root user.
- **Free tier behavior:** Render puts an idle service to sleep and Neon scales its compute to zero when idle, so the first request after a quiet period is slow. Open the health URL a few minutes before a demo.
- **Second deployment:** the same Docker image on Railway is planned for a few days before the demo.

To deploy yourself: create a Render web service from this repository using the Docker runtime, set the environment variables from the table above (database values from Neon, plus the JWT and admin variables), set the health check path to `/actuator/health`, turn Auto-Deploy off, and add the service's deploy hook URL as the GitHub secret `RENDER_DEPLOY_HOOK_URL`. After that, every merge into `main` deploys automatically.

## 12. Monitoring

Prometheus and Grafana are included as an optional Docker Compose profile:

```bash
docker compose --profile monitoring up -d --build
```

- Prometheus: http://localhost:9090 (it scrapes `/actuator/prometheus` of the app)
- Grafana: http://localhost:3000 (user `admin`, password from `GRAFANA_ADMIN_PASSWORD`)

Two dashboards are provisioned automatically:

- **HallMess Overview:** application up, uptime, JVM heap and threads, HTTP requests by status, average latency, CPU, database connections and garbage collection.
- **HallMess Business Metrics:** custom counters for the domain: `token_validated_total` and `token_rejected_total` (by reason) for staff scans, plus `meal_opt_in_total` and `bills_generated_total`, which fill with data as those features record them.

Without the profile, plain `docker compose up --build` starts only the app and the database.

## 13. Project structure

```
.
|-- .github/workflows/ci.yml      CI and deploy pipeline
|-- Dockerfile                    multi-stage image
|-- docker-compose.yml            app, database and optional monitoring profile
|-- .env.example                  environment variable placeholders
|-- monitoring/                   Prometheus config and Grafana provisioning
|-- src/main/java/com/hallmess/
|   |-- auth/                     register, login, logout, JWT
|   |-- user/                     users, roles, resident profiles, admin endpoints
|   |-- menu/                     menu items (Flyweight)
|   |-- meal/                     meals, cutoff and locking
|   |-- selection/                opt-in and out, meal-off periods
|   |-- token/                    tokens, QR, scan validation (Factory, Adapter)
|   |-- report/                   counts, waste report, exports (Bridge)
|   |-- billing/ payment/         bills and payments (in progress)
|   |-- config/                   security, clock, scheduling, seeding
|   `-- common/                   ApiError and exception handling
|-- src/main/resources/static/    pages, css/ and js/api.js
`-- src/test/java/                unit and integration tests
```

## 14. Team

| Member | Responsibility |
|---|---|
| Mukta (Member 1) | Authentication and security, user and resident management, fixed charges, billing and payments |
| Shohana (Member 2) | Menu and meals, meal selection and cutoff rules, meal-off periods, reports and exports |
| Anwesha (Member 3) | Meal tokens, QR codes and staff scanning, project skeleton, Git workflow, CI/CD, Docker, deployment, monitoring, documentation |

## 15. Known limitations and roadmap

- The billing and payment modules are still being built, so bills cannot be generated yet.
- A login page is planned. Until then, logging in is done through the API or Swagger.
- Swagger UI does not have an Authorize button yet, so protected endpoints are best tested with a tool such as curl.
- A scheduled job that marks unscanned tokens as EXPIRED after their meal day is planned.
- The database schema is managed by Hibernate rather than migration files, which is enough for this project but would need migrations for a real deployment.
- The free hosting tiers sleep when idle.
