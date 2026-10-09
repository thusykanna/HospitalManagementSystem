# QLess Hospital — Requirements v2.0

Status: Day 1 documentation prepared; awaiting Developer B review. No application features are implemented yet.

This is the repository's business source of truth for the hospital MVP. It follows the supplied `HOSPITAL_30_DAY_MASTER_PLAN.md` and `DEV_A_30_DAILY_PROMPTS.md`. API proposals are in [docs/CONTRACTS.md](docs/CONTRACTS.md); unresolved details below require team agreement before their implementation day.

## 1. Purpose and scope

Patients book a doctor's session at a hospital, receive a permanent appointment number, and physically check in at reception or an authorized kiosk. Reception admits walk-ins within a separate allocation. A doctor serves eligible checked-in patients through a session-specific queue. Patients can view booking and queue status.

This is a portfolio/interview MVP for routine, non-emergency appointments. Clinically urgent cases require the hospital's triage process. The queue algorithm does not determine medical urgency.

Use two fictional demo hospitals. No real health records, diagnoses, prescriptions, card handling, or real payment processing. PayHere integration is sandbox-only. Real hospital onboarding, microservices, Redis, Kafka, Kubernetes, advanced analytics, and automatic refunds are outside the MVP.

## 2. The v2 design baseline

The attached master plan explicitly replaces the older generic branch/service, fixed-slot, and three-lane design. This document follows the attached plans only; neighbouring folders are not reference sources for this task.

| Superseded assumption described in the attached plan | Hospital v2 rule |
|---|---|
| Generic tenants, branches, services, and counters | Hospitals, departments, doctors, and doctor sessions |
| Generated individual fixed time slots | Book one session with capacity and a session window |
| Three weighted lanes, 3:2:1 | SWRR between PRIORITY:3 and APPOINTMENT:2; WALK_IN is fallback only |

The attached plan also requires authorized late-number reentry, manual payment reconciliation, PATIENT/RECEPTIONIST/DOCTOR/HOSPITAL_ADMIN roles, and manual refund handling. Do not import additional business defaults that the attached plan does not define.

Use the plan's technical practices: a modular monolith, PostgreSQL constraints and locking, Flyway, authenticated authorization, injected `Clock`, deterministic tests, transactional outbox, after-commit realtime hints, fictional data, and teammate review.

## 3. Glossary

| Term | Meaning |
|---|---|
| Hospital scope | The hospital boundary used to authorize staff and scope records |
| Doctor session | A hospital, doctor, local date/time window, fee, capacity, and check-in policy |
| Appointment | A patient's reservation for a doctor session |
| Appointment number | Permanent sequential number allocated within one session; not a consultation time |
| Booking code | Opaque check-in credential; never a public queue identifier |
| Admission source | ONLINE or WALK_IN; determines which allocation is consumed |
| Queue token | Developer B's record created after physical arrival and successful admission/check-in |
| Lane | PRIORITY, APPOINTMENT, or WALK_IN; scheduling category, independent of admission source |
| Eligible waiting patient | A physically checked-in person whose token and session permit selection now |
| SWRR | Smooth weighted round-robin: distributes turns between eligible priority and appointment lanes |
| Idempotency | Repeating the same operation key and payload has the same effect as one operation |
| Outbox | Notification jobs stored in the same database transaction as the business change |
| Reconciliation | Staff review of a payment whose outcome cannot safely confirm the booking |

## 4. Roles, hospital authorization, and privacy

| Role | Permitted responsibility |
|---|---|
| PATIENT | Register/login, browse public catalog, book, view and cancel own eligible appointments |
| RECEPTIONIST | Authorized hospital intake, physical check-in, walk-in admission, audited routine priority approval, session Call Next |
| DOCTOR | Authorized assigned sessions, queue view, consultation actions |
| HOSPITAL_ADMIN | Configure their hospital's departments, doctors, sessions, and limited summaries |

Staff access requires both an authorized role and hospital membership. Doctor actions additionally require the correct doctor/session assignment. Never trust a body/query `hospitalId` as authorization. Patient appointment access requires ownership and correct resource scope. Staff/admin identities are seeded or provisioned through authorized administration, never public self-registration.

Wrong-hospital or another patient's private resources return 404 without revealing their existence. Missing/invalid authentication returns 401; a disallowed role on an otherwise accessible operation returns 403.

Public catalog responses contain public hospital/doctor/session information only. Public tracking identifiers are opaque and unguessable. Public queue displays and WebSocket hints contain no patient names, contact details, booking codes, appointment IDs, clinical information, or staff priority reasons. Booked-appointment tracking requires authenticated patient ownership. Walk-in tracking uses an unguessable limited-use/expiring link, as the attached V18-B plan specifies; exact lifetime and credential details require B review.

## 5. Hospital catalog and doctor sessions [A]

Each session belongs to one hospital and an assigned doctor, with a local date, start/end time, hospital time zone, total/online/walk-in capacities, consumed counts, next appointment number, fee, check-in window/cutoff, and state. Departments and doctor assignments are hospital-scoped.

Validate a positive total capacity, nonnegative allocations and fee, start before end, appropriate check-in window, and no overlapping sessions for the same doctor. Proposed time convention: store event timestamps as UTC instants and interpret session schedules in the hospital's zone; confirm with Developer B. No demo time zone or currency is frozen by this document.

Session status names and closure semantics are proposed in the contracts. Configuration changes cannot reduce allocations below already consumed admissions or invalidate existing reservations silently. Fees are snapshotted on booking; changing a session fee does not change an existing appointment's amount.

## 6. Capacity invariants [A, consumed through ports by B]

For each session:

```text
0 <= onlineConsumed <= onlineCapacity
0 <= walkInConsumed <= walkInCapacity
onlineConsumed + walkInConsumed <= totalCapacity
onlineCapacity + walkInCapacity <= totalCapacity
```

The proposed allocation default is exact equality, for example `20 = 15 online + 5 walk-in`; the team must confirm whether intentionally unallocated capacity is allowed before Day 5.

- A new online reservation consumes one online place, including a pending paid booking's 15-minute hold.
- Walk-in admission consumes one walk-in place and respects the total cap in the same transaction as token creation.
- Check-in uses an existing online reservation; it does not consume another place.
- Priority approval changes a token's lane, not its source allocation or admission count.
- Eligible pre-check-in cancellation or pending-hold expiry releases an online place exactly once.
- Proposed interpretation for team review: a completed consultation does not make an admission place available again; capacity limits admissions over the entire session, not simultaneous occupancy.
- Queue no-show/leave transitions must not silently release booking capacity. Any future walk-in reversal policy needs an explicit shared decision.
- All capacity-changing operations use database transactions, consistent row locks, and constraints. A stale availability display cannot guarantee a successful admission.

## 7. Online booking and appointment numbers [A]

Booking requires an authenticated patient and a bookable doctor session. Allocate the appointment and its number atomically with capacity consumption. Proposed starting number: 1; later numbers increase within that session. Confirm the starting convention before Day 7.

Numbers never change and are never reused after cancellation or expiry. A cancellation can free capacity without filling the old numerical gap. Free sessions confirm immediately. Paid sessions begin as `PENDING_PAYMENT` and consume capacity until confirmed, cancelled, or expired.

An idempotency key is scoped to the authenticated patient and operation. Same key and same normalized payload return the original result without consuming capacity or allocating a new number. Same key with a different payload returns an explicit conflict. Concurrent duplicate requests must satisfy the same rule.

Booking creates no queue token. An appointment number describes reservation order, not a guaranteed consultation time or a live queue position. A patient's My Appointments screen shows hospital, doctor, session window, number, check-in code, and booking/payment status without promising an exact consultation time.

## 8. Physical check-in, walk-ins, and priority [A + B boundary]

An authorized receptionist or authorized hospital kiosk workflow verifies physical presence. Kiosk authentication is a shared design decision; there is no new public KIOSK role or anonymous write permission in this plan.

Booked check-in validates code, hospital, doctor/session/date, confirmed booking, paid-or-free payment eligibility, and the session's check-in window. It uses already reserved capacity and remains permitted when the online allocation is full if other eligibility checks pass. The booking check-in update and B's token insertion commit or roll back together. Repeated check-in must never create a second token.

Walk-in registration first admits against the walk-in and total capacities through A's `WalkInAdmissionPort`; B creates the token in the same transaction. If token insertion fails, the admission/count change rolls back too.

Normal booked patients enter APPOINTMENT; normal walk-ins enter WALK_IN. Authorized staff may approve routine priority for either source. Record the staff ID, approval timestamp, and an agreed nonclinical reason code; do not collect diagnoses or free-text medical details. Patient self-selection never grants priority. A token belongs to exactly one lane.

## 9. Scheduling and late arrival [B; requirements shared]

- SWRR operates only on eligible PRIORITY (weight 3) and APPOINTMENT (weight 2) lanes.
- With both lanes continuously backlogged, turns follow the 3:2 distribution. With one eligible lane, that lane proceeds.
- WALK_IN is selected only when neither of those lanes has an eligible waiting token. Continuous booked/priority demand may therefore delay ordinary walk-ins; the UI must explain this policy.
- Within APPOINTMENT, choose the lowest eligible appointment number. Within PRIORITY, order by approval timestamp; within WALK_IN, order by check-in sequence, with deterministic ties agreed by B.
- Never wait for an absent appointment number, and never interrupt an active consultation.
- Example: #5 is absent and #6 is waiting, so #6 may be served. If #5 arrives within the permitted window while #6 is serving, #6 finishes. At a later appointment-lane turn, eligible #5 precedes eligible #7.
- Serialize Call Next for one doctor's session queue so a token cannot be called twice and there is at most one active CALLED/SERVING consultation in that queue.

Booking no-show means never checked in by the applicable end-of-session policy. Queue no-show means a checked-in token missed a call; these are different states. After session end, never-checked-in confirmed appointments become booking `NO_SHOW`. Check-in after cutoff requires an authorized, audited staff exception if permitted. Exact boundaries and exception rules require review before their implementation.

## 10. Cancellation and payment [A]

Cancellation is allowed for eligible `CONFIRMED` or `PENDING_PAYMENT` appointments under a configured cutoff. After check-in or serving, the patient cancellation API cannot release the reservation. Preserve appointment numbers and make repeated cancellation consistent. The cancellation cutoff is a pending team policy, not the historical fixed-slot rule.

Paid sessions use a 15-minute hold and sandbox checkout. Only a verified server notification can confirm payment, after validating signature, merchant/order, amount, currency, and gateway status. Notifications are idempotent. A browser return URL is not proof of payment.

Expiry and callbacks must serialize their state transitions. If expiry wins, a later valid successful notification does not revive the booking or reclaim capacity; record the payment outcome and flag manual reconciliation. Proposed consistent handling for team review: successful callbacks for cancelled bookings also require reconciliation without revival. Payment history and booking status stay separate. Paid cancellations may need manual refund flags; no automatic refund API or refund eligibility promise is included.

## 11. Lifecycle separation

```mermaid
stateDiagram-v2
    [*] --> PENDING_PAYMENT: Paid session booking
    [*] --> CONFIRMED: Free session booking
    PENDING_PAYMENT --> CONFIRMED: Verified payment before expiry
    PENDING_PAYMENT --> EXPIRED: Hold expires
    PENDING_PAYMENT --> CANCELLED: Eligible cancellation
    CONFIRMED --> CHECKED_IN: Physical check-in and token commit
    CONFIRMED --> CANCELLED: Eligible cancellation
    CONFIRMED --> NO_SHOW: Session ends without check-in
```

Queue states belong to B. Proposed minimum flow: `WAITING -> CALLED -> SERVING -> COMPLETED`, with authorized cancellation/no-show transitions. Recall is an event, not a new booking status. Queue reactivation details require B review; no additional time-window default is assumed.

```mermaid
flowchart LR
    Patient[Patient books doctor session] --> Booking[A: reservation, capacity, permanent number]
    Booking --> Arrival[Physical arrival and authorized check-in]
    Arrival --> Port[A: booking.api validation or walk-in admission]
    Port --> Token[B: create one queue token in same transaction]
    Token --> Select[B: eligible lane selection and Call Next]
    Select --> Doctor[Doctor serves and completes]
```

## 12. Notifications, realtime, and technical boundaries

One modular Spring Boot backend, one React/TypeScript frontend, and one PostgreSQL database. Docker supports local/deployment environments; AWS EC2/RDS/Caddy is the planned deployment option. Verify supported versions and starters on Day 2; Day 1 pins no dependencies.

A owns `auth`, `hospital`, `doctor`, `session`, `booking`, `payment`, `notification`, patient/admin screens, and migrations for those tables. B owns `queue`, `realtime`, reception/doctor/kiosk/tracking screens, queue migrations, and `infra/`. `common`, Docker conventions, CI conventions, and contracts are shared.

B calls A's `booking.api` ports instead of appointment repositories/entities. A must not use B's queue repositories/entities for summaries; agree a read DTO interface when needed. Port mutations join the caller transaction. Network, SMTP, gateway, and WebSocket calls happen outside database transactions; realtime hints are emitted after commit and clients refetch an authorized snapshot.

Notification outbox writes commit with the business event. Workers claim jobs with locks, retry failures, and suppress duplicate jobs. Do not promise exactly-once SMTP delivery: a crash after sending but before recording success may repeat an email.

Use one ordered Flyway sequence, finalized at PR merge. Never edit an applied migration. `V01-A` is a task identifier, not a Flyway version. Day 1 creates no database migrations.

## 13. Acceptance scenarios for later implementation

| ID | Scenario and required outcome | Owner |
|---|---|---|
| AC-01 | Ten different requests compete for the last online place: one success, nine capacity conflicts, one new number | A |
| AC-02 | Sequential/concurrent identical idempotency retries return one appointment; mismatched payload conflicts | A |
| AC-03 | Online and walk-in allocations plus total cap hold; priority changes cause no extra admission | A + B |
| AC-04 | Absent #5 does not block #6; timely late #5 can precede #7 without interrupting #6 | A + B |
| AC-05 | Verified priority yields one token, one admission, and an audit record | B, A admission contract |
| AC-06 | Backlogged PRIORITY/APPOINTMENT follow 3:2; WALK_IN runs only when both are ineligible/empty | B |
| AC-07 | Twenty concurrent Call Next requests cannot duplicate calls or allow two active consultations | B |
| AC-08 | Invalid payment data cannot confirm; valid duplicate notifications confirm once; expiry race is safe | A |
| AC-09 | A rolled-back business operation leaves no outbox job; concurrent workers cannot claim the same job | A |
| AC-10 | Private cross-hospital/other-patient access is denied; public payloads contain no personal information | A + B |
| AC-11 | Book -> arrive -> check in -> call -> serve -> complete updates authorized patient tracking | A + B |
| AC-12 | Tested Docker deployment, persistent data, HTTPS smoke checks, and recovery documentation | A + B |

These are future test specifications, not passing feature tests. Today's documentation walkthroughs are in [docs/learning/day-01.md](docs/learning/day-01.md).

## 14. Decisions that need team review

| Decision | Proposed direction / required agreement | Resolve before |
|---|---|---|
| Capacity allocation sum | Prefer online + walk-in = total; agree whether unused allocation is allowed | Day 5 |
| Capacity after consultation | Proposed admission count remains consumed; agree any reversal policy explicitly | Before admission implementation |
| First appointment number | Proposed start at 1; subsequent numbers increase and are never reused | Day 7 |
| Session states and closure | Agree status enum and treatment of existing reservations/check-ins | Days 5–6 |
| Check-in/cancellation window | Configure open/cutoff; agree exact boundary and staff exception authorization/audit | Days 5, 10, 13 |
| Duplicate patient/session booking | Agree one active reservation policy; do not import the old global limit | Day 8 |
| API shapes and transaction locks | Review proposals in CONTRACTS; finalize port signatures on Day 7 | Days 2–7 |
| Kiosk identity and tracking access | Authorized hospital device/session; authenticated appointment ownership; limited-use/expiring walk-in credential | Before B intake/tracking |
| Queue no-show/reactivation and tie rules | B proposes deterministic policy consistent with late-number requirements | Before B scheduler/actions |
| Manual reconciliation visibility | Agree which authorized hospital staff can view/update payment flags | Before Day 22 |
| Payment after cancellation | Proposed reconciliation without revival; confirm terminal-state handling | Before payment implementation |

No pending item authorizes implementing another day. Scope cuts may reduce charts, printing, ETA refinement, rescheduling, refunds, reminders, and report polish; they cannot remove authorization, safe capacity, physical check-in, audited priority, correct scheduling, concurrency checks, or deployment verification.

Day 1 is documentation only. Per the user's instructions, work remains on `feature/dev-a` and `CLAUDE.md` is omitted.
