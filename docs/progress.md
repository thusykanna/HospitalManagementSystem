# QLess Hospital v2 — Progress and review

## V07-B — Queue admission design and token allocator

Developer B branched `v07-b-queue-admission-design-and` from `main` at
`e1454a2`. PRs #12 and #13 merged Day 06. PR #14 merged the Day 07 A
interfaces after the earlier handoff note below.

- Added a session-local counter, UUID token IDs, display codes starting at
  `Q-1`, internal request and response records, and replay by source and
  arrival ID. V8 backfills existing queue numbers without changing V6 or V7.
- Verified both booking ports using mocks. Real admission services, HTTP
  endpoints and end-to-end booking rollback remain on their later days.
- A clean Java 25 build passed all 102 backend tests on disposable PostgreSQL
  16 databases, including 10 allocator tests and one V7-to-V8 upgrade test.
  Four simultaneous arrivals received distinct codes. Four concurrent retries
  of one arrival produced one token and one event.
- V8 and the display code format need co-developer review before merge.
  [Day 07 B walkthrough, review checklist and PR draft](learning/day-07-b.md)

## V07-A — Appointment schema and cross-module ports

2026-12-28. Branch `v07-a-appointment-schema-and-cross` starts at `f11dbf9` after PRs #12 and #13. Local implementation complete. PR, review and teach-back pending.

- V7 adds patient-scoped booking keys, permanent session numbers, fee snapshots, booking and payment states, and online allocation accounting. Verify migration numbering before merge.
- Added AppointmentCheckInPort and WalkInAdmissionPort under booking.api. See [Day 7 handoff](learning/day-07.md) for transaction ordering and the Day 8 insert contract.
- Backend `./mvnw -o test` passed 91 tests with 0 failures, errors or skips. The 15 new cases cover PostgreSQL constraints, allocation changes and port contracts. HTTP booking, race tests and queue integration remain scheduled for later days.

## V06-B — Queue schema and token state machine

Branch `v06-b-queue-schema-and-token` started from `main` at `5849af3`
after Day 05 PRs #10 and #11 merged. The earlier pending CI note was
superseded by the [successful frontend run](https://github.com/thusykanna/HospitalManagementSystem/actions/runs/51827147978).

- Proposed Flyway V6 adds `doctor_queue_state`, `queue_tokens` and
  `token_events`. Coordinate the version with Developer A before merge.
- Added internal transitions, session locking, a single-active-token index
  and transactional history. HTTP 409 was tested through a test-only MVC
  controller. Production queue endpoints and allocation remain future work.
- Clean Maven build on Java 25 with Testcontainers PostgreSQL 16 passed
  all 68 tests, including 18 new queue tests. Flyway applied V1 through V6
  in disposable databases. No persistent application database was migrated.
- Co-developer review and teach-back are pending.
  [Day 06 B walkthrough and PR draft](learning/day-06-b.md)
## V06-A — Hospital admin configuration APIs

2026-12-27. Branch `v06-a-hospital-admin-configuration-apis` starts at `5849af3` after Day 5 PRs #10 and #11. Local implementation complete. PR, teammate review and teach-back pending.

- Added hospital-scoped department, doctor assignment and session CRUD with live HOSPITAL_ADMIN checks. Session closure preserves counters. V4 and V5 constraints are reused without a new migration.
- Backend `./mvnw test` passed 58 tests, including eight new admin integration tests with signed tokens and PostgreSQL 16. No failures, errors or skips.
- See [Day 6 API walkthrough](learning/day-06.md) for request examples, assignment identity and closure rules to review.

## V05-B — CI and early infra proof of life

Developer B branched `v05-b-ci-and-early-infra` from `main` at `a04c21c`
after Day 04 PRs #8 and #9 merged. Co-developer review, teach-back and the
first GitHub-hosted check are pending.

- Added [frontend CI](../.github/workflows/frontend.yml), a local HTTP smoke
  test, environment file rules and an [infrastructure plan](../infra/README.md).
  Used the local demo option. No AWS provisioning or public HTTPS deployment.
- Workflow syntax passed actionlint. Clean installs on macOS and in a
  disposable Linux Node 24 container passed lint, all 27 tests, the TypeScript
  and Vite build, and smoke checks for both routes and their entry assets.
  Removing JS and CSS separately in a temporary copy caused the expected failures.
- Dependency review remains open. npm audit reported one critical finding
  for Vite and three high findings across React Router, parse5 and undici.
  The runtime-only audit flagged React Router. No package versions changed.
- [Day 05 study guide and PR draft](../frontend/docs/DAY_05_LEARNING.md)
## V05-A — Doctor session model and capacities

2026-12-25. Branch `v05-a-doctor-session-model-and` starts at `a04c21c` after PRs #8 and #9. Local implementation complete. PR, teammate review and teach-back pending.

- V5 adds doctor sessions with scoped assignments, capacity limits, fee, check-in window and cross-hospital overlap protection. Verify migration numbering before merge.
- Public GET availability filters by hospital, doctor and local date. Only OPEN sessions appear. Remaining counts are snapshots.
- [Day 5 walkthrough](learning/day-05.md) covers the opt-in demo and proposed allocation, closure and check-in rules.
- Backend `./mvnw test` passed 50 tests including 18 new session cases on PostgreSQL 16. No failures, errors or skips.

## V04-B — Patient discovery pages

Developer B created `v04-b-patient-discovery-pages` from `main` at `aaddf3b`
after both Day 3 merges and Developer A's catalog merge in PR #8.
The earlier PR status below reflects the time Developer A wrote it.

- Connected the signed-in patient workspace and public `/hospitals` directory
  to the existing catalog endpoints. Added searchable lists, profile links,
  responsive navigation, empty states and failure recovery.
- All 27 frontend tests passed, including eight discovery tests. TypeScript,
  production build and lint passed. Browser checks used Spring Boot with
  disposable PostgreSQL 14 and the demo catalog. Verified search, selection,
  profile reload and return navigation at desktop and mobile widths across the flow.
- Co-developer review and teach-back are pending.
  [Day 04 walkthrough and PR draft](../frontend/docs/DAY_04_LEARNING.md)

## V04-A — Hospital, department, doctor catalog

2026-12-24. Branch `v04-a-hospital-department-doctor-catalog` starts at `b1a8b59` after Day 3 PRs #6 and #7 merged. Local implementation complete. PR, teammate review and teach-back pending.

- Flyway V4 adds hospitals, departments, doctors and assignments. Recheck the migration number against main before merge.
- Public GET routes follow the Day 4 contract. The optional `departmentId` filter is restricted to the requested hospital. Staff memberships remain separate.
- See [Day 4 walkthrough](learning/day-04.md) for the opt-in two-hospital seed and API examples.
- Backend `./mvnw test` passed all 32 tests against the test suite's PostgreSQL 16 setup, including five catalog tests. No failures, errors or skips.

## V03-B — Register/login screens

Developer B created `v03-b-register-login-screens` from `main` at `de830e0`
after both Day 2 merges and Developer A's Day 3 merge in PR #6.
Implementation is ready for co-developer review. Teach-back is pending.

- Connected patient registration, sign-in, session restoration and role-based
  navigation to the merged backend. Sign-out clears the tab and query cache.
- Frontend build, lint and all 19 tests passed. A browser run against Spring
  Boot and isolated PostgreSQL verified registration, login, reload, denial of
  the doctor route to a patient, sign-out and the signed-out redirect.
  Staff membership switching used simulated HTTP responses.
- [Day 3 walkthrough, review checklist and PR draft](../frontend/docs/DAY_03_LEARNING.md)

## Earlier working agreement

At the 2026-12-22 checkpoint, Dev A's Day 2 PR #5 and Dev B's Day 2 PR #4
had merged into `main` at `5763522`. Branch `v03-a-identity-jwt-and-roles`
included that baseline. The entries below describe earlier checkpoints.

## frontend API and navigation

Developer B implemented the frontend foundation on 2026-12-17 on
`v02-b-typed-frontend-api-and`, based on `main` at `4359eef`.
Merged through PR #4. Teach-back completion has not been verified.

- Day 1 baseline verified in Git. PR #1 merged V01-B (frontend), PR #2 merged
  V01-A (requirements and proposed contracts), and PR #3 updated this log.
  The original V01-A notes below describe the earlier working state.
- Added a typed JSON client, error mapping, TanStack Query, loading and error
  views and a role guard around the four local workspace placeholders.
- Frontend checks passed. `npm run build` includes strict type checking,
  `npm run lint` passed, and `npm test` passed all 18 tests. HTTP responses
  were simulated. Live authentication and hospital membership remain future work.
- [Day 2 study guide and review checklist](../frontend/docs/DAY_02_LEARNING.md)

## Working agreement for the original V01-A entry

*   Developer: A.
*   Current authorized scope: V02-A / Day 2 backend foundation, approved through the user's step-by-step setup and edits.
*   Current branch: `v02-a-spring-boot-and-local` (verified locally on 2026-12-19).
*   Sources: this repository and the three user-attached `DEV_A_30_DAILY_PROMPTS.md`, `DEV_B_30_DAILY_PROMPTS.md`, and `HOSPITAL_30_DAY_MASTER_PLAN.md` files.
*   The user chose to omit `CLAUDE.md`; do not recreate it.
*   Day 1 was documentation only. Day 2 implementation is recorded below; later-day business features remain outside this scope.
*   Co-developer review and user authorization govern progression. Written future requirements are not permission to implement them.

## V01-A — Requirements v2 + contract ownership

User workflow: implement one explicitly authorized day at a time, explain it,
verify it, and obtain co-developer review. Do not implement Day 2 or later work
without the user's next permission and the required merged prerequisites.

Prepared: 2026-10-09. Status: **documentation prepared; validation and Developer B review pending**.

| Deliverable | Local status |
| --- | --- |
| [REQUIREMENTS.md](../REQUIREMENTS.md): v2 rules, glossary, diagrams, acceptance scenarios | Prepared; team review pending |
| [CONTRACTS.md](CONTRACTS.md): ownership, endpoint/DTO proposals, port transaction boundary | Prepared; A/B agreement pending |
| [ADR 0001](adr/0001-appointment-number-vs-queue-order.md) | Prepared; review pending |
| [Day 1 learning notes](learning/day-01.md): explanations and three walkthroughs | Prepared; teach-back pending |
| This progress record and PR-description draft | Prepared |

At the Day 1 documentation checkpoint, no application implementation or passing application tests were claimed. API shapes, representation conventions, and detailed policies remain proposals until reviewed. Day 2 implementation and validation are recorded below.

### Validation record

Documentation checks will verify local links, embedded JSON examples, complete Day 1 requirements, consistency of proposed contracts, absence of `CLAUDE.md`, and unchanged branch. Application builds/tests are not applicable to this documentation-only repository stage. Record actual results after running the checks.

### Co-developer review

- [ ] Developer B reviews v2 rules and ADR.
- [ ] Both developers agree on ownership and required port transaction/rollback guarantees.
- [ ] Both developers review endpoint/DTO proposals and record decisions from REQUIREMENTS section 14.
- [ ] Developer A explains the three learning walkthroughs in their own words.
- [ ] Five interactive questions are completed one at a time.
- [ ] V01-A is reviewed and merged through the agreed workflow.

Reviewer/date: pending. V01-B status: not verified. No PR, commit, push, or merge was performed during the Day 1 documentation task. Day 2 was subsequently authorized by the user; the prerequisite A/B merge gate has not been independently verified in this session.

### Local PR-description draft

Title: **V01-A — Requirements v2 + contract ownership**

The doctor-session MVP needs a shared business baseline before booking and queue work can integrate. This change documents hospital/role boundaries, separate online/walk-in capacity, permanent appointment numbers, physical check-in, and PRIORITY:3/APPOINTMENT:2 SWRR with walk-in fallback.

It adds proposed API/DTO contracts, the booking/queue transaction boundary, an ADR explaining number versus queue order, and three learning/acceptance walkthroughs. Developer B review is pending. At that checkpoint, changes remained on `feature/dev-a` and `CLAUDE.md` was omitted. Validation was documentation-only; no application code or migrations were included.

## V02-A — Spring Boot and local database

Recorded: 2026-12-19. Updated: 2026-12-22. Status: **implementation merged through PR #5; last recorded test run had five passing tests**. These supplemental progress notes are being reconciled on the Day 3 branch.

| Deliverable | Evidence/status |
| --- | --- |
| Maven backend, Java 25, Spring Boot 4.1.3 | Compiles; application startup observed |
| Actuator health | User supplied HTTP response with PostgreSQL `db` status UP |
| Compose PostgreSQL 16 and Mailpit | User supplied healthy container status for both |
| Local JDBC configuration | `local` profile connects to `qless` |
| Flyway baseline | V1 recorded successfully; local restart skips reapplication |
| UTC Clock bean | Registered in `TimeConfiguration`; application starts with it |
| Common API errors | 400/404/405/415 mappings; safe unexpected-error response |
| Testcontainers smoke test | Fresh `qless_test` database; V1 execution asserted |
| Automated error tests | 400, 404, 405 and safe unexpected 500 verified |
| Day 2 learning notes (`docs/learning/day-02.md`) | Previously prepared; file is missing from this checkout and needs recovery; interactive teach-back pending |

### Validation record

Assistant ran `./mvnw -o test` from `backend` on 2026-12-19 after the final handler edit: **5 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**. The suite comprises one PostgreSQL/Flyway smoke test and four MVC error-response tests.

The baseline intentionally creates no business tables. Mailpit application delivery, business features, authentication errors and automated HTTP health checks are not covered. Mockito dynamic-agent warnings were observed; they did not fail the suite.

### Review and handoff

- [x] Day 1 baseline verified in Git as recorded by Developer B above.
- [ ] Developer B reviews shared common code, Compose configuration and proposed error codes.
- [ ] Complete five learning questions one at a time.
- [ ] Review and stage intended files, excluding `.DS_Store` and generated `target` output.
- [x] Day 2 implementation merged through PR #5; these supplemental notes are not yet committed.

No commit, push, PR or merge was performed by the assistant in this session. Day 3 is not started.

### Day 2 PR-description draft

Title: **V02-A — Spring Boot and local database**

Adds the Java 25 / Spring Boot 4.1.3 Maven backend and local PostgreSQL 16 / Mailpit Compose services. The backend connects through a local profile, exposes Actuator health, tracks an initial Flyway migration, provides an injectable UTC Clock, and returns consistent MVC errors with safe unexpected-error responses.

Validation: five passing tests cover startup and baseline migration against a fresh Testcontainers PostgreSQL database, plus 400/404/405/500 error responses. Local health and migration restart behavior were checked manually. The Day 2 merge prerequisites are now verified; detailed shared error-code agreement and teach-back remain unverified.

## V03-A — Hospital access checks

Added HospitalAccessService.requireRole and tested hospital isolation and membership removal. All 25 backend tests passed. Future staff endpoints must call this service and scope their queries to the returned hospital ID.

Added opt-in local staff seeding. All 27 tests passed with Testcontainers, including repeat setup and protection against promoting a patient with a matching email. See docs/learning/day-03.md for local instructions.
