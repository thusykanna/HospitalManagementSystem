# QLess Hospital frontend

Patients can register and sign in. Staff sign in with existing accounts.
The Day 3 API supplies the roles and hospital memberships that determine
which of the four workspace placeholders appear.

## Run locally

Use Node.js `24.10.0` and npm `11.18.0`. Tests simulate HTTP and can run
independently. For a live login, use a running QLess backend or start one
from the repository root with Docker Compose, Java 25 and Maven.

```sh
docker compose up -d --wait postgres
export JWT_SECRET_BASE64="$(openssl rand -base64 32)"
mvn -f backend/pom.xml spring-boot:run -Dspring-boot.run.profiles=local
```

Keep the generated secret in the backend terminal only. Generating a new
one invalidates earlier tokens. In a second terminal at the repository root, run

```sh
cd frontend
npm ci
npm run dev
```

Open the local URL Vite prints. Stop the server with `Ctrl+C`.
Vite proxies `/api` to `http://127.0.0.1:8080`. If Spring Boot uses a different
port, run e.g. `QLESS_API_ORIGIN=http://127.0.0.1:18073 npm run dev`.

## Commands

| Command | Purpose |
| --- | --- |
| `npm run dev` | Start Vite's development server with live updates. |
| `npm run typecheck` | Check TypeScript application, test, and config files. |
| `npm run build` | Check TypeScript, then produce deployable assets in `dist/`. |
| `npm run preview` | Serve an existing build locally for inspection. |
| `npm run lint` | Run Oxlint with warnings and errors treated as failures. |
| `npm test` | Run all Vitest and Testing Library checks once. |
| `npm run test:watch` | Rerun tests as files change while learning. |

Vite's current template supplies Oxlint for linting. The Day 1 requirement calls
for a lint command without specifying a particular linter.

## Routes

| URL | Screen |
| --- | --- |
| `/` | Your workspaces, or a redirect to sign-in |
| `/register` | Create a patient account |
| `/login` | Patient and staff sign-in |
| `/patient` | Patient workspace placeholder |
| `/reception` | Reception workspace placeholder |
| `/doctor` | Doctor workspace placeholder |
| `/admin` | Hospital admin workspace placeholder |
| Any unmatched path | Page not found, with a return-home link |

The guard controls which placeholder renders. The backend must authorize
each protected request. Production hosting needs to forward `/api` to Spring
Boot and serve `index.html` for direct visits to frontend routes.

## Read next

- [Day 1 learning guide](docs/DAY_01_LEARNING.md)
- [Day 1 review notes](docs/DAY_01_REVIEW.md)
- [Day 2 learning guide and review checklist](docs/DAY_02_LEARNING.md)
- [Day 3 authentication walkthrough and review checklist](docs/DAY_03_LEARNING.md)
- [Progress and review status](../docs/progress.md)
