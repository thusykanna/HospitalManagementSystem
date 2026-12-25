# Day 05 infrastructure

The local demo builds the QLess frontend, serves it over HTTP on this computer
and checks the files a browser would request. The check closes its temporary
server on success or failure. It uses the existing Vite dependency and Node 24.
You can run it without AWS, Docker, PostgreSQL, Spring Boot or a secrets file.

## Reproduce the frontend job

From the repository root with Node 24 and npm 11 installed, run the steps in
[Frontend CI](../.github/workflows/frontend.yml).

```sh
cd frontend
npm ci
npm run lint
npm test
npm run build
npm run smoke
```

Use a fresh checkout if you need to keep an existing `node_modules` directory.
The install replaces that directory using the committed lockfile.
The build type-checks the app, tests and config before creating `dist/`.

Expect four lines beginning with `OK` for the current build. The
[smoke test](../frontend/scripts/smoke.mjs) binds to an available loopback
port. It checks that both `/` and `/hospitals` serve the built HTML, then
fetches the JavaScript and CSS referenced in that HTML. Each response must
be nonempty with status 200 and the expected content type. This catches a
missing asset even if a server returns the app's HTML fallback in its place.

The smoke test checks static delivery. It does not run React in a browser,
call the API, or verify public TLS. For an interactive, database-backed check,
follow the [local application walkthrough](../README.md#run-locally).

## What runs on GitHub

The workflow checks pull requests targeting `main` and pushes to `main`.
A manual run is available once the workflow is on the default branch
([GitHub event rules](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#workflow_dispatch)).
Review the **Frontend CI / frontend** result on the pull request. If it
fails, open the first failing step and reproduce that command locally.

The job requests only read access to repository contents and does not save
checkout credentials. The two actions are pinned to full commit IDs.
When updating them, compare the pins with the official
[checkout](https://github.com/actions/checkout/releases) and
[setup-node](https://github.com/actions/setup-node/releases) releases.
See [GitHub's workflow security guidance](https://docs.github.com/en/actions/reference/security/secure-use).
No application secrets, deployment keys or cloud roles are required.

## Local configuration

[.env.example](.env.example) documents optional settings. The workflow,
Vite and Spring Boot do not automatically load this file under `infra/`.
Leave it unchanged and export only the values needed by the relevant process.

- For the frontend, set `QLESS_API_ORIGIN` only to override the local Vite
  proxy target. Keep credentials out of URLs and
  [client-visible Vite settings](https://vite.dev/guide/env-and-mode#env-variables).
- For the local API, run `export JWT_SECRET_BASE64="$(openssl rand -base64 32)"`
  in the backend terminal. Keep it out of commits, logs and screenshots.
  A new signing secret invalidates previously issued tokens.
- Use the optional local seed flags only with demo data. See the existing
  [staff setup](../docs/learning/day-03.md) and [catalog setup](../docs/learning/day-04.md).
- Check `git check-ignore -v .env infra/.env backend/.env frontend/.env`
  from the repository root. Only placeholder examples should be tracked.
  Review `git diff --cached` for accidental credentials before committing.

## Dockerfile plan for team review

Keep the existing [local Compose services](../compose.yaml) for development.
The following is a plan for later production packaging. No production images,
deployment workflow or changes to Developer A's backend are included here.

| Proposed file | Build | Runtime and verification |
| --- | --- | --- |
| `infra/frontend.Dockerfile` | Use `frontend/` as context. Install from the lockfile with Node 24 and build with Vite. | Copy only `dist/` into the Caddy image. Route `/api/*` to Spring before applying the SPA fallback. Verify direct visits to `/hospitals` and a real API response. |
| `infra/backend.Dockerfile` | Use `backend/` as context. Package the Spring Boot JAR with JDK 25 and the Maven wrapper. | Copy the executable JAR into a Java 25 runtime, run as a non-root user and inject configuration at runtime. Agree on a minimal readiness response with Developer A. |
| Build exclusions and persistent data | Exclude local environment files, credentials, build outputs, dependency directories and Git metadata from each build context. Pin and review base images. | Keep PostgreSQL data and Caddy certificate state outside replaceable containers. Test restart, backup restoration and rollback on disposable data. |

Review the [Docker multi-stage build guide](https://docs.docker.com/build/building/multi-stage/)
and the [EC2 and HTTPS checklist](EC2_HTTPS_CHECKLIST.md) with both developers
before any deployment.
