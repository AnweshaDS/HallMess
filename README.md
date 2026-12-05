# HallMess - Hostel Meal Management System

HallMess digitizes the dining system of a student hall or hostel. Residents choose which meals they will eat before a cutoff time, the mess manager cooks to real counts, dining staff verify each meal with a one-time QR token, and monthly bills are generated from actual usage and paid online.

Live demos: https://hallmess.onrender.com (Render) and https://hallmess-production.up.railway.app (Railway). Both run the same code from the `main` branch and share one Neon database, so accounts, meals and bills are the same on both sites. Render's free hosting sleeps when idle, so the first request after a quiet period can take about a minute. API documentation: `/swagger-ui.html`.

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

1. **Meal opt-in with a cutoff.** Residents opt in or out of daily meals before a cutoff time. The mess manager sees the expected meal counts and plans the cooking from them. A scheduled job locks each meal once its cutoff has passed.
2. **One-time QR tokens.** Each meal is verified with a one-time QR token that dining staff scan. A token cannot be used twice, and guests get their own separate tokens.
3. **Automatic monthly bills.** Bills are generated from scanned meals, guest meals and fixed charges, adjusted for meal-off periods. Residents pay their bills online through a payment gateway adapter.
4. **Role-based access.** Four roles (resident, mess manager, dining staff, hall admin), each with its own permissions and landing page.

### Roles

| Role | Landing page | What the role can do |
|---|---|---|
| RESIDENT | `/token.html` | Registers an account, opts in or out of meals, sets meal-off periods, views own tokens and QR codes, buys guest tokens, views and pays own bills |
| MANAGER | `/dashboard.html` | Manages menu items and meals, sees expected counts and the waste report, exports reports as CSV or PDF |
| STAFF | `/scan.html` | Scans QR codes at the counter and sees whether the token is accepted or why it was rejected |
| ADMIN | `/admin-users.html` | Creates manager, staff and admin accounts, manages users and fixed charges, generates bills, views all payments, and can use the manager pages |

### How a meal token works

1. A resident opts in to a meal before its cutoff. The system issues one token for that selection.
2. If the resident opts out again before the cutoff, the token is revoked. Opting in again brings the same token back with a fresh code, so the old QR code stops working.
3. On the meal day the resident shows the QR code on the token page.
4. Staff scan the code. The server changes the token from ISSUED to USED in a single conditional database update, so two simultaneous scans of the same code can never both succeed.
5. The scanner shows one of these outcomes: VALID, ALREADY_USED, REVOKED, EXPIRED, NOT_TODAY or NOT_FOUND.
6. Only tokens that were scanned (USED) are billed. The waste report compares opted-in meals with scanned meals.

Guest tokens work the same way. A resident buys one for an open meal before its cutoff, and the guest meal is charged at the price stored on the token.

### How billing and payment work

1. On the first day of each month at 02:00 (Asia/Dhaka) a scheduled job generates the previous month's bills. An admin can also generate or regenerate a month from the API.
2. Each bill has line items of four types: MEAL (scanned resident meals), GUEST_MEAL (scanned guest meals), FIXED_CHARGE (a monthly flat charge or a per-day charge) and REBATE (a negative line for per-day charges on days inside a meal-off period).
3. A resident opens the bills page and pays the whole bill. The payment goes through the `PaymentGateway` interface, implemented by an adapter around a mock payment provider.
4. For the demo, the mock provider approves every account except one that starts with `DECLINE`. A declined attempt is saved in the payment history and the API answers 402. A successful payment marks the bill PAID. Paying an already paid bill answers 409.

## 2. Technology stack

| Area | Technology |
|---|---|
| Language and framework | Java 25, Spring Boot 4.2.0 (Spring Framework 7) |
| Build | Maven (wrapper included) |
| Database | PostgreSQL 16 (Neon in production), Spring Data JPA and Hibernate |
| Security | Spring Security 7, JWT bearer tokens (OAuth2 resource server), BCrypt password hashing |
| API documentation | springdoc OpenAPI 3.0.3 (Swagger UI with an Authorize button) |
| QR codes | ZXing 3.5.3 |
| PDF export | OpenPDF 3.0.5 |
| Frontend | Plain HTML, CSS and JavaScript served by Spring Boot (no separate frontend host) |
| Testing | JUnit 5, Mockito, AssertJ, MockMvc, Testcontainers (PostgreSQL) |
| Containers | Docker (multi-stage image), Docker Compose |
| Monitoring | Spring Boot Actuator, Micrometer, Prometheus, Grafana |
| CI/CD | GitHub Actions |
| Hosting | Render and Railway (application), Neon (database) |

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
    GitHub -->|"push to main"| Railway["Railway"]
    Railway --> App
```

The code is organized by feature. Every feature has the same layers: a controller (HTTP and role rules), a service (business logic), a repository (database access) and DTOs (what goes in and out of the API, so entities and password hashes are never exposed).

Shared conventions:

- Errors always use one JSON format: `{timestamp, status, error, message, path}`.
- All time checks use an injected `java.time.Clock` set to the Asia/Dhaka time zone, so cutoffs behave the same on every host and tests can fix the time.
- All configuration comes from environment variables. No secrets are stored in the repository.
- Two scheduled jobs run inside the app: one locks meals past their cutoff every minute, and one generates last month's bills on the first of each month.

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
        datetime createdAt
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
        string reason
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
        string type
        boolean active
    }
    BILL {
        long id
        date billingMonth
        decimal totalAmount
        string status
        datetime generatedAt
    }
    BILL_ITEM {
        long id
        string type
        string description
        int quantity
        decimal unitAmount
        decimal amount
    }
    PAYMENT {
        long id
        decimal amount
        string method
        string reference
        string status
        string failureReason
        datetime paidAt
    }
```

Notes:

- Relationships shown as `(resident_id)` store the resident's id as a plain column, so the feature packages stay independent of each other.
- A selection is unique per resident and meal. A meal is unique per date and type. A token code is unique across the table. A bill is unique per resident and month.
- Fixed charges are not linked to bills by a foreign key. The billing code reads the active charges and copies them into bill items, so old bills never change when a charge is edited.
- Token statuses are ISSUED, USED, EXPIRED and REVOKED. Bill statuses are GENERATED and PAID. Payment statuses are SUCCESS and FAILED.
- A JWT blacklist table (`jwt_blacklist`) stores logged-out tokens until they expire.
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
| Reports | `GET /api/manager/meals/{mealId}/counts`, `GET /api/manager/reports/waste`, `GET /api/manager/reports/waste/export?month=YYYY-MM&format=csv\|pdf` | MANAGER or ADMIN |
| Resident tokens | `GET /api/tokens/me?date=YYYY-MM-DD`, `GET /api/tokens/{id}/qr` (PNG) | RESIDENT |
| Guest tokens | `POST /api/guest-tokens`, `GET /api/guest-tokens/me`, `GET /api/guest-tokens/{id}/qr` | RESIDENT |
| Staff scan | `POST /api/staff/tokens/validate` with `{"code": "..."}` | STAFF |
| Bills | `POST /api/admin/bills/generate?month=YYYY-MM&regenerate=true\|false`, `GET /api/bills/me`, `GET /api/bills/{id}` | Generate: ADMIN. Own bills: RESIDENT. Read one: RESIDENT (own), MANAGER, ADMIN |
| Payments | `POST /api/bills/{id}/payments`, `GET /api/admin/payments` | Pay: RESIDENT. History: ADMIN |

HTTP status codes: 201 for creation, 204 for deletion, 400 for validation errors, 401 for a missing or invalid token, 402 for a declined payment, 403 for a wrong role or someone else's bill, 404 for a missing record, 409 for conflicts such as a passed cutoff, a duplicate, an already used token or an already paid bill.

Every business outcome of a staff scan (accepted or rejected) is returned as HTTP 200 with an `outcome` field, so the scanner screen can always show the reason.

## 6. Security

- **Authentication:** register, log in and log out with JWT bearer tokens. The token is sent in the `Authorization: Bearer ...` header. Logging out adds the token to a blacklist, so it stops working immediately.
- **Password hashing:** passwords are hashed with BCrypt. Hashes are never returned by the API.
- **Authorization:** roles are enforced on the server with `@PreAuthorize` (method security). Residents can only reach their own data: the resident is taken from the login token, never from a request parameter, a resident opening another resident's QR code gets a 404, and paying someone else's bill is refused with 403.
- **Stateless API:** there are no sessions or cookies, so CSRF protection does not apply.
- **Public paths:** only login, register, the health check, Swagger, and the static pages. Everything else requires a valid token.
- **Secrets:** the JWT secret, database credentials and the seeded admin account come from environment variables. `.env` is git-ignored and only `.env.example` with placeholders is committed.
- **Front end:** pages insert server text with `textContent`, never `innerHTML`, so user input such as a guest name cannot inject scripts. Each page checks the role in the saved token and sends users back to the login page when it is missing or expired.
- **Production hardening:** on the live sites only the health endpoint is exposed from Actuator.

## 7. Design patterns

Patterns are used where they solve a real problem, not for decoration.

### Factory (token creation)

`TokenFactory` is the single place that knows how to build a meal token or a guest token: initial status, unique random code, timestamp from the injected clock, price copied from the meal. Services never construct tokens by hand, so the creation rules cannot drift apart between resident and guest tokens, they are easy to unit test, and a new token type means one new method in one place.

### Adapter (QR generation)

The application needs "turn this string into a QR image", but the ZXing library exposes its own classes (`QRCodeWriter`, `BitMatrix`, `MatrixToImageWriter`). The `QrGenerator` interface is the target the rest of the code depends on, and `ZxingQrGenerator` adapts ZXing to it. Changing the library only touches the adapter, and tests can use a fake generator without ZXing.

### Adapter (payments)

Billing code depends on the `PaymentGateway` interface. `MockPaymentGatewayAdapter` adapts the `MockPaymentProvider`, which stands in for a third-party SDK with its own vocabulary: amounts in minor units, channel codes and status codes. The adapter converts the amount, the payment method and the provider's answer, so a real payment provider can replace the mock without touching the billing logic.

### Proxy (bill access)

`BillServiceProxy` wraps `BillServiceImpl` behind the same `BillService` interface. It is a protection proxy, because it checks that a resident reads only their own bills before anything is returned, and a caching proxy, because it keeps paid bills (which can never change) and bill owners in small least-recently-used caches. Unpaid bills are never cached, so residents always see current amounts.

### Bridge (report export)

A report (`WasteReport`) and an export format (`CsvExporter`, `PdfExporter`) vary independently. The `Report` abstraction holds an `Exporter` implementation, so adding a new report or a new format is one new class instead of a class for every combination.

### Flyweight (menu items)

The same menu items ("Rice and chicken curry") appear in many meals. `MenuItemFlyweightFactory` keeps one shared, immutable representation per menu item and reuses it instead of creating a new copy for every meal in a response.

### Singleton (configuration)

Meal settings live in a single `MessConfig` bean. Spring creates exactly one instance and injects it everywhere, so all services read the same values and there is one global access point without a hand-written static singleton.

## 8. Testing

- **Unit tests** (JUnit 5, Mockito, AssertJ) cover the business logic: token factory, token service, scan validation with every outcome, the resident token service, the QR adapter, cutoff and meal-off rules, bill calculation, the bill proxy, the payment adapter, report calculations and exporters.
- **Integration tests** start the full application with a real PostgreSQL container (Testcontainers) and send requests through MockMvc with the Spring Security filter chain. They cover login and logout, role checks (401 and 403), the token flow, the scan-once rule, guest tokens, cutoff handling, the opt-in flow that creates a token, bill generation and payments.
- There are more than 140 automated tests, and all of them run in CI on every pull request.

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

The app listens on http://localhost:8080. Open http://localhost:8080/login.html to use the system, or http://localhost:8080/swagger-ui.html for the API (log in with `POST /api/auth/login`, click Authorize and paste the `accessToken`). The seeded admin account is created on first start from `ADMIN_EMAIL` and `ADMIN_PASSWORD`. It is created only when that email does not exist yet, so to change the admin, use a new `ADMIN_EMAIL` or reset the local database with `docker compose down -v`.

To create staff and manager accounts, log in as the admin and open the Accounts page (`/admin-users.html`). Residents register themselves on `/register.html`.

Pages:

| Page | For |
|---|---|
| `/login.html`, `/register.html` | Everyone |
| `/token.html`, `/guest.html`, `/meals.html` | Residents: tokens and QR codes, guest tokens, meal opt-in |
| `/bills.html`, `/pay.html` | Residents: bills and payment |
| `/scan.html` | Staff: scanner (uses the device camera, which needs HTTPS or localhost) |
| `/dashboard.html`, `/menu-admin.html` | Manager and admin: counts, waste report, menu and meals |
| `/admin-users.html` | Admin: accounts and roles |

### Environment variables

| Variable | Purpose | Notes |
|---|---|---|
| `SPRING_DATASOURCE_URL` | JDBC URL of the database | Default points at a local PostgreSQL. Compose sets it for the container. Must start with `jdbc:postgresql://` and, for Neon, end with `?sslmode=require`. |
| `DB_USER` | Database user | Default `hallmess` |
| `DB_PASSWORD` | Database password | Required |
| `JWT_SECRET` | Key used to sign tokens | Required, at least 32 characters. Use a different value on each deployment. |
| `JWT_EXPIRY_MINUTES` | Token lifetime | Compose default 60 |
| `ADMIN_EMAIL` | Seeded admin login | Required |
| `ADMIN_PASSWORD` | Seeded admin password | Required, at least 8 characters |
| `GRAFANA_ADMIN_PASSWORD` | Grafana admin password | Only for the monitoring profile |
| `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE` | Which Actuator endpoints are public | Default `health,info,prometheus`. Production uses `health`. |
| `DDL_AUTO` | Hibernate schema mode | Default `update` |
| `PORT` | HTTP port | Default 8080. Render and Railway set it automatically. |
| `JAVA_TOOL_OPTIONS` | JVM options | Optional. Railway uses `-Xmx400m` to fit its 1 GB trial limit. |
| `app.timezone` | Time zone for cutoffs and schedules | Default `Asia/Dhaka` |

Docker Compose gives shell variables priority over `.env`. If a login does not work after you edited `.env`, check that you have not exported an old `ADMIN_EMAIL` or `ADMIN_PASSWORD` in your terminal.

## 10. CI/CD and Git workflow

### Pipeline (GitHub Actions)

`.github/workflows/ci.yml` has two jobs:

- **build-and-test** runs on every pull request and every push to `develop` and `main`. It sets up Java 25, runs `./mvnw -B verify` (all unit and integration tests) and uploads the test reports.
- **deploy** runs only on a push to `main` and only after build-and-test succeeds. It calls the Render deploy hook, which is stored as the repository secret `RENDER_DEPLOY_HOOK_URL`. Render's own auto-deploy is turned off, so this pipeline is the only thing that deploys to Render.

Railway is connected to the same `main` branch through the Railway GitHub app and redeploys by itself on every push to `main`.

### Branches and protection

- `main` is the deployed branch and `develop` is the integration branch. Work happens on `feature/...` branches.
- Both `main` and `develop` are protected with GitHub rulesets: changes must come through a pull request, at least one approval from another team member is required, the `build-and-test` check must pass, the branch must be up to date, force pushes and deletion are blocked, and there is no bypass list.
- Feature branches are merged into `develop` through pull requests. Releases from `develop` to `main` are separate pull requests merged with a merge commit.
- Commit messages follow a short convention such as `feat(token): ...`, `fix(...)`, `test(...)`, `build: ...`, `ci: ...`, `ops: ...`, `docs: ...`.

## 11. Deployment

The same Docker image runs on two hosts, Render and Railway, and both connect to the same Neon database. Any change made on one site (an account, a meal, a bill) is visible on the other.

- **Docker image:** multi-stage build (Maven on a Java 25 JDK image, then a slim Java 25 JRE image), running as a non-root user.
- **Database:** one Neon PostgreSQL project in Singapore, shared by both hosts and connected through environment variables. Neon scales its compute to zero when idle, so the first database request after a quiet period is slow.

### Render (primary)

A Render web service built from the repository `Dockerfile` (Free instance, Singapore region), health check on `/actuator/health`. Render puts an idle service to sleep, so open the health URL a few minutes before a demo.

To deploy yourself: create a Render web service from this repository using the Docker runtime, set the environment variables from the table above (database values from Neon, plus the JWT and admin variables), set the health check path to `/actuator/health`, turn Auto-Deploy off, and add the service's deploy hook URL as the GitHub secret `RENDER_DEPLOY_HOOK_URL`. After that, every merge into `main` deploys automatically.

### Railway (second deployment)

1. Use the same Neon database as Render: copy its host, database, user and password from the Neon Connect panel (use the direct host, not the one with `-pooler`).
2. In Railway, create a project with Deploy from GitHub repo, choose this repository and the `main` branch. Railway finds the `Dockerfile` and builds it. Install the Railway GitHub app for this repository so branches load and auto-deploy works.
3. Add these variables on the service: `SPRING_DATASOURCE_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET` (a new value), `JWT_EXPIRY_MINUTES`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health` and `JAVA_TOOL_OPTIONS=-Xmx400m`. Do not set `PORT`, because Railway provides it.
4. Under Settings, then Networking, generate a public domain and open `/actuator/health`. It should answer `{"status":"UP"}`.
5. The database already has its tables and accounts from Render, so log in with the existing accounts. The seeder only creates the admin when that email does not exist yet.

The Railway trial gives a one-time credit that lasts 30 days, with 1 GB of memory per service.

## 12. Monitoring

Prometheus and Grafana are included as an optional Docker Compose profile:

```bash
docker compose --profile monitoring up -d --build
```

- Prometheus: http://localhost:9090 (it scrapes `/actuator/prometheus` of the app)
- Grafana: http://localhost:3000 (user `admin`, password from `GRAFANA_ADMIN_PASSWORD`)

Two dashboards are provisioned automatically:

- **HallMess Overview:** application up, uptime, JVM heap and threads, HTTP requests by status, average latency, CPU, database connections and garbage collection.
- **HallMess Business Metrics:** custom counters for the domain: `token_validated_total` and `token_rejected_total` (by reason) for staff scans, `meal_opt_in_total` for opt-ins and `bills_generated_total` for generated bills.

Without the profile, plain `docker compose up --build` starts only the app and the database. On the live sites only `/actuator/health` is public, so the health check is the monitoring endpoint there.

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
|   |-- meal/                     meals, cutoff and locking (scheduler)
|   |-- selection/                opt-in and out, meal-off periods
|   |-- token/                    tokens, QR, scan validation (Factory, Adapter)
|   |-- report/                   counts, waste report, exports (Bridge)
|   |-- billing/                  bills, fixed charges, monthly job (Proxy)
|   |-- payment/                  payments and the gateway (Adapter)
|   |-- config/                   security, clock, scheduling, seeding
|   `-- common/                   ApiError and exception handling
|-- src/main/resources/static/    pages, css/ and js/api.js
`-- src/test/java/                unit and integration tests
```

## 14. Team

| Member | Responsibility |
|---|---|
| Mukta2004 (Member 1) | Authentication and security, user and resident management, fixed charges, billing and payments, bills and payment pages, Project Slide |
| shohana-57 (Member 2) | Menu and meals, meal selection and cutoff rules, meal-off periods, reports and exports, Project Report |
| AnweshaDS (Member 3) | Meal tokens, QR codes and staff scanning, project skeleton, Git workflow, CI/CD, Docker, Render and Railway deployment, monitoring, shared page theme and navigation |

## 15. Known limitations and roadmap

- Payments are simulated. The mock provider approves any account except one starting with `DECLINE`, and a real gateway would replace the adapter.
- There is no separate admin dashboard. Admins use the manager dashboard and have an extra Accounts page.
- A scheduled job that marks unscanned tokens as EXPIRED after their meal day is planned.
- The database schema is managed by Hibernate rather than migration files, which is enough for this project but would need migrations for a real deployment.
- Both hosts use free tiers: Render sleeps when idle, Neon scales to zero, and the Railway trial ends after 30 days or when its credit is used up.
- Both deployments write to the same database, so a schema change deployed on one host is also applied for the other. In this project both hosts always run the same `main` code, so this is not a problem.
