# Day 05 — From a pull request to a working frontend build

By the end, you should be able to explain how a frontend can pass all its
React tests and still fail when someone opens a page directly.

## Follow one change through CI

Imagine you change the hospital search from Day 04 and open a pull request
targeting `main`. Open [frontend.yml](../../.github/workflows/frontend.yml)
beside [package.json](../package.json) and trace the steps.

| Workflow section | What to look for |
| --- | --- |
| `on` | A pull request targeting `main` checks the proposed changes. A push to `main` checks the merged result. |
| `permissions` | The job reads the repository. Publishing and deploying are outside this job. |
| `runs-on` | GitHub provides an Ubuntu runner with a fresh workspace. |
| `defaults.run.working-directory` | Shell commands start in `frontend/`. The action input for the npm cache still uses the repository-relative lockfile path. |
| `uses` | Reuse the pinned checkout and Node setup actions. |
| `run` | Execute the same commands you can run in your terminal. A failing command stops the following checks by default. |

## Reproduce the job

Run the [five commands](../../infra/README.md#reproduce-the-frontend-job)
from the repository root as shown there. Predict the outcome before each command.

1. **Install.** `npm ci` starts clean and expects the dependency manifest
   and lockfile to agree. [setup-node](https://github.com/actions/setup-node#caching-global-packages-data)
   caches npm downloads. Each run still creates its own installed dependency tree.
2. **Lint.** Oxlint flags rule violations. The script treats warnings as failures.
3. **Test.** Vitest checks application behavior using simulated API responses.
   Find the Day 04 test that switches hospitals.
4. **Build.** `tsc -b` checks TypeScript. Vite generates HTML and bundles in
   `frontend/dist/`. Open its `index.html` and find the generated script URL.
5. **Smoke test.** Read [smoke.mjs](../scripts/smoke.mjs). A temporary HTTP
   server listens only on this machine. The script fetches the built pages
   and assets, then closes the server in `finally` even if a check fails.

## Experiment with a broken build

From `frontend/`, after a successful build, use the following in a disposable
checkout. It changes only the generated `dist/` output. The final two commands
rebuild the files and repeat the test.

```sh
mv dist/assets dist/hidden-assets
npm run smoke
npm run build
npm run smoke
```

The first smoke test should fail. A fallback can return HTML when the browser
asks for a missing script. Even HTTP 200 is insufficient if the response type
is wrong. The second run should pass with freshly generated assets.

## Review with Developer A

- [ ] Compare the event filters, action pins and permissions with the team's CI conventions.
- [ ] Trace a failed check to its local command. Review any npm audit findings separately.
- [ ] Explain why no database or JWT signing secret belongs in this job.
- [ ] Review the [Dockerfile plan](../../infra/README.md#dockerfile-plan-for-team-review)
      and [cloud checklist](../../infra/EC2_HTTPS_CHECKLIST.md).
- [ ] Once the pull request is published, check the hosted run before merging.

## Interview explanation

“I automated linting, tests and the production build for the frontend. I also
served the output on a temporary local port and checked a direct visit to a
React route. A missing script can return a successful HTML response, so I check
the asset types too. The job runs without cloud credentials.”

## Pull request draft

**V05-B — CI and early infra proof of life**

Adds frontend checks on pull requests and pushes to main, plus a disposable
HTTP smoke test. Includes environment file protection, a placeholder template,
a Dockerfile plan and an EC2 cost and HTTPS checklist. The local demo uses
the actual QLess frontend. No cloud resources or database changes are included.
