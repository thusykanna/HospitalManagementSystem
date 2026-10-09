# QLess Hospital frontend — Day 1

Developer B's `V01-B` scaffold: a welcome page, four workspace placeholders,
shared navigation, and an unknown-page fallback. All content is local.

## Run locally

Verified with Node.js `24.10.0` and npm `11.18.0`.
From the repository root:

```sh
cd frontend
npm ci
npm run dev
```

Open the local URL Vite prints. Stop the server with `Ctrl+C`.
The `package-lock.json` records dependency versions; `npm ci` installs
that dependency tree without updating the lockfile.

## Commands

| Command | Purpose |
| --- | --- |
| `npm run dev` | Start Vite's development server with live updates. |
| `npm run typecheck` | Check TypeScript application, test, and config files. |
| `npm run build` | Check TypeScript, then produce deployable assets in `dist/`. |
| `npm run preview` | Serve an existing build locally for inspection. |
| `npm run lint` | Run Oxlint; warnings and errors fail the check. |
| `npm test` | Run the seven Vitest/Testing Library checks once. |
| `npm run test:watch` | Rerun tests as files change while learning. |

Vite's current template supplies Oxlint for linting. The Day 1 requirement calls
for a lint command without specifying a particular linter.

## Routes

| URL | Screen |
| --- | --- |
| `/` | Welcome |
| `/patient` | Patient workspace placeholder |
| `/reception` | Reception workspace placeholder |
| `/doctor` | Doctor workspace placeholder |
| `/admin` | Hospital admin workspace placeholder |
| Any unmatched path | Page not found, with a return-home link |

Workspace selection is navigation, not login or authorization. Hosting later
needs SPA fallback to `index.html` for direct page visits. Vite already provides
that behavior during local development.

## Read next

- [Day 1 learning guide](docs/DAY_01_LEARNING.md)
- [Co-developer review notes and PR description](docs/DAY_01_REVIEW.md)
- [Progress and review status](../docs/progress.md)

The scaffold has no API client, authentication flow, backend changes, database
migrations, CI workflow, deployment, or queue implementation.
