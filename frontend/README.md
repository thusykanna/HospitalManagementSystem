# QLess Hospital frontend

The Day 1 welcome page and four workspace placeholders now use the Day 2
navigation and role guard. A local preview supplies all four roles. The app
does not request a real session or load data from a hospital backend.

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
| `npm test` | Run all Vitest and Testing Library checks once. |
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

The guard controls which placeholder renders. Real authentication and server
permission checks are still pending. Hosting later needs SPA fallback to
`index.html` for direct page visits. Vite provides this during local development.

## Read next

- [Day 1 learning guide](docs/DAY_01_LEARNING.md)
- [Day 1 review notes](docs/DAY_01_REVIEW.md)
- [Day 2 learning guide and review checklist](docs/DAY_02_LEARNING.md)
- [Progress and review status](../docs/progress.md)

The typed JSON client is exercised with mocked HTTP responses in tests.
Endpoint names and data formats in the shared contracts are still proposals.
