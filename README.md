# QLess Hospital

QLess Hospital is a web application for finding doctors and managing routine outpatient visits across multiple hospitals. The goal is to let patients reserve a place in a doctor's session and follow their turn after they arrive.

**The current demo covers doctor discovery and sign-in.** Visitors can search the directory without an account. Patients can register, and staff can sign in to workspaces linked to their hospital memberships. Booking and live queues are planned.

[Run locally](#run-locally) · [Try the demo](#try-the-demo) · [API reference](#api-reference) · [Run the checks](#run-the-checks)

## What works today

| User | Available features |
| --- | --- |
| Visitor | Search hospitals, browse departments, and open a doctor's profile for a specific hospital and department. |
| Patient | Create an account, sign in, reopen the directory from the patient workspace, and sign out. |
| Hospital staff | Sign in with an existing account and switch hospitals when multiple memberships are available. Reception, doctor, and hospital admin screens are placeholders. |

## Planned visit workflow

1. **Book a session.** A patient chooses a doctor and session at a hospital. The reservation receives a permanent appointment number for that session.
2. **Check in on arrival.** Reception verifies the booking and issues a queue token. Walk-ins use a separate allocation within the same session capacity.
3. **Follow the queue.** The doctor calls eligible patients, and patients see their queue status and approximate wait. Staff can approve routine priority requests.

The design separates **reservation order** from **who is ready to be seen**. If patient #5 is absent, the doctor can call #6. If #5 checks in before the cutoff while #6 is being seen, #6 finishes uninterrupted. At the next appointment turn, #5 goes ahead of a waiting #7.

See the [queue ordering decision](docs/adr/0001-appointment-number-vs-queue-order.md) for the scheduling rules and the [MVP requirements](REQUIREMENTS.md) for planned features, including notifications and PayHere sandbox payments. The project uses fictional data and excludes emergency triage and clinical records.

## Architecture

The application has a React frontend, one Spring Boot backend, and a PostgreSQL database. During local development, Vite forwards browser requests under `/api` to Spring Boot.

```mermaid
flowchart LR
    UI["React in the browser"] -->|"/api requests"| Vite["Vite dev server"]
    Vite -->|HTTP| API["Spring Boot REST API"]
    API -->|JDBC| DB[("PostgreSQL 16")]
```

| Layer | Technology and responsibility |
| --- | --- |
| [Frontend](frontend/src/) | React 19 and strict TypeScript render the screens. React Router handles navigation, TanStack Query manages server data, and Tailwind CSS provides styling. |
| [Backend](backend/src/main/java/com/qless/backend/) | Java 25 and Spring Boot 4.1 serve the REST API. Spring Security validates JWT access tokens. Hospital memberships determine which staff roles apply at each hospital. |
| [Database](backend/src/main/resources/db/migration/) | PostgreSQL 16 stores accounts, memberships, hospitals, departments, doctors, and assignments. Flyway applies versioned schema changes at startup. |

A doctor can work in more than one hospital. Each directory entry links the doctor to a department at a particular hospital. Staff permissions are stored separately, so appearing in the directory grants no staff access.

## Run locally

Install JDK 25, Node.js 24 with npm 11, Docker with Compose, and OpenSSL. The backend includes the Maven Wrapper. Start Docker and open two terminals at the repository root. The commands below use Bash or Zsh.

### 1. Start PostgreSQL and the API

In the first terminal, start the database and load the fictional hospital directory.

```sh
docker compose up -d --wait postgres
cd backend
export JWT_SECRET_BASE64="$(openssl rand -base64 32)"
QLESS_SEED_CATALOG=true ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

The local profile connects to PostgreSQL on port `5432` and serves the API on port `8080`. Keep the generated signing key in the backend terminal. Generating a new key invalidates earlier sign-ins.

The [sample catalog](backend/src/main/resources/db/demo/catalog.sql) persists in the Docker volume. On later starts, omit `QLESS_SEED_CATALOG=true`. Staff accounts have a [separate optional setup](docs/learning/day-03.md).

### 2. Start the frontend

In the second terminal, install the locked dependencies and start Vite.

```sh
cd frontend
npm ci
npm run dev
```

Open the URL Vite prints, usually [http://localhost:5173](http://localhost:5173). If the API runs on a different port, set `QLESS_API_ORIGIN` before starting Vite. See the [frontend guide](frontend/README.md) for an example.

### Try the demo

1. Select **Find a doctor** on the sign-in page. The sample directory lists **Lakeview Hospital** and **Riverside Hospital**.
2. Choose **Lakeview Hospital → General Medicine → Dr. Nila Silva**. The profile should show that department, hospital, and the `Asia/Colombo` time zone.
3. Select **Sign in → Create a patient account**. Register with fictional details, sign in, and refresh the page to check that your session is restored.

To stop the demo, press `Ctrl+C` in each terminal and run `docker compose stop postgres` from the repository root. This keeps the local data for your next run.

## API reference

These routes are implemented in the [catalog controller](backend/src/main/java/com/qless/backend/hospital/PublicCatalogController.java) and [authentication controller](backend/src/main/java/com/qless/backend/auth/AuthController.java).

| Method | Path | Access | Purpose |
| --- | --- | --- | --- |
| GET | `/api/public/hospitals` | Public | List hospitals and their time zones. |
| GET | `/api/public/hospitals/{hospitalId}/departments` | Public | List departments at a hospital. |
| GET | `/api/public/hospitals/{hospitalId}/doctors` | Public | List doctor assignments. Optionally filter by `departmentId`. |
| POST | `/api/auth/register` | Public | Create a patient account. |
| POST | `/api/auth/login` | Public | Exchange credentials for an access token and user details. |
| GET | `/api/auth/me` | Bearer token | Retrieve the current user's roles and hospital memberships. |

To check the API independently of the frontend, run the following command. With the sample catalog loaded, the JSON response should include both hospitals.

```sh
curl -fsS http://localhost:8080/api/public/hospitals
```

## Run the checks

Start each block at the repository root. The frontend tests simulate HTTP responses and can run independently of the backend.

```sh
cd frontend
npm ci
npm run lint
npm test
npm run build
npm run smoke
```

The frontend uses Oxlint, Vitest, and React Testing Library. The build runs strict TypeScript checks before Vite bundles the app.

[Frontend CI](.github/workflows/frontend.yml) runs these checks on pull requests
targeting `main` and pushes to `main`. The smoke test serves the build on a
temporary local port and verifies the HTML, JavaScript and CSS. See the
[infrastructure guide](infra/README.md) for configuration and deployment planning.

Backend integration tests use Testcontainers to start a separate PostgreSQL 16 database. Keep Docker running.

```sh
cd backend
JWT_SECRET_BASE64="$(openssl rand -base64 32)" ./mvnw test
```

## Explore the code

Follow the **General Medicine** example through the code to see where each part of the search happens.

1. [DiscoveryPage](frontend/src/pages/DiscoveryPage.tsx) reads the hospital and department IDs from the URL.
2. The [catalog client](frontend/src/api/catalog.ts) requests doctors assigned to that department at the selected hospital.
3. The [catalog service](backend/src/main/java/com/qless/backend/hospital/CatalogService.java) checks that the hospital exists. The [repository](backend/src/main/java/com/qless/backend/hospital/CatalogRepository.java) queries PostgreSQL for matching assignments.
4. Once the list loads, typing `Nila` filters it in the browser. Each keystroke works on the list already in memory.

### Further reading

- [Frontend walkthrough](frontend/docs/DAY_04_LEARNING.md) explains directory navigation, search, and error handling.
- [Day 05 learning guide](frontend/docs/DAY_05_LEARNING.md) explains how to reproduce the frontend job and diagnose a broken build.
- [Backend walkthrough](docs/learning/day-04.md) shows how to query the demo hospitals and filter doctors by department.
- [Shared contracts](docs/CONTRACTS.md) describe proposed API shapes and module boundaries for upcoming features.
- [Project progress](docs/progress.md) tracks implementation, verification, and team review.
