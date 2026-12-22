# QLess Hospital v2 — Progress and review

## Working agreement

## frontend API and navigation

Developer B implemented the frontend foundation on 2026-12-17 on
`v02-b-typed-frontend-api-and`, based on `main` at `4359eef`.
Developer A review, teach-back and merge are pending.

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
*   Authorized scope: V01-A / Day 1 only.
*   Current branch: `feature/dev-a`; no new branch is requested or authorized.
*   Sources: this repository and the three user-attached `DEV_A_30_DAILY_PROMPTS.md`, `DEV_B_30_DAILY_PROMPTS.md`, and `HOSPITAL_30_DAY_MASTER_PLAN.md` files.
*   The user chose to omit `CLAUDE.md`; do not recreate it.
*   Day 1 changes are documentation only. No feature implementation, dependency setup, database migration, or later-day task is authorized.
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

No claim is made that a backend/frontend exists or that application tests pass. API shapes, representation conventions, and detailed policies are proposals until reviewed. README and Developer B’s implementation areas are unchanged.

### Validation record

Documentation checks will verify local links, embedded JSON examples, complete Day 1 requirements, consistency of proposed contracts, absence of `CLAUDE.md`, and unchanged branch. Application builds/tests are not applicable to this documentation-only repository stage. Record actual results after running the checks.

### Co-developer review

- [ ] Developer B reviews v2 rules and ADR.
- [ ] Both developers agree on ownership and required port transaction/rollback guarantees.
- [ ] Both developers review endpoint/DTO proposals and record decisions from REQUIREMENTS section 14.
- [ ] Developer A explains the three learning walkthroughs in their own words.
- [ ] Five interactive questions are completed one at a time.
- [ ] V01-A is reviewed and merged through the agreed workflow.

Reviewer/date: pending. V01-B status: not verified. No PR, commit, push, or merge has been performed for this documentation task. No Day 2 work has started; it requires the preceding A/B merge gate and separate user permission.

### Local PR-description draft

Title: **V01-A — Requirements v2 + contract ownership**

The doctor-session MVP needs a shared business baseline before booking and queue work can integrate. This change documents hospital/role boundaries, separate online/walk-in capacity, permanent appointment numbers, physical check-in, and PRIORITY:3/APPOINTMENT:2 SWRR with walk-in fallback.

It adds proposed API/DTO contracts, the booking/queue transaction boundary, an ADR explaining number versus queue order, and three learning/acceptance walkthroughs. Developer B review is pending. Per the user’s preferences, changes remain on `feature/dev-a` and `CLAUDE.md` is omitted. Validation is documentation-only; no application code or migrations are included.
