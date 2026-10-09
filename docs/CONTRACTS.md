# QLess Hospital v2 — Shared contracts

Version: V01-A. Status: **proposed; awaiting Developer A/B review**.

These are design contracts for later daily tasks, not implemented endpoints, Java interfaces, or database migrations. Business rules come from [REQUIREMENTS.md](../REQUIREMENTS.md). Developers must agree on these shapes before depending on them; do not describe them as already approved.

## 1. Ownership

| Area | Owner | Boundary |
|---|---|---|
| auth, hospital, doctor, session | A | Identity, authorized membership, public catalog, admin configuration |
| booking, booking.api | A | Reservations, numbers, capacity, and queue-facing admission/check-in ports |
| payment, notification | A | Sandbox payment state, reconciliation flags, notification outbox |
| queue, realtime | B | Tokens, lanes, queue selection/state, tracking, change hints |
| Patient and hospital-admin UI | A | Uses reviewed REST DTOs |
| Reception, doctor, kiosk, tracking UI; infra | B | Uses reviewed REST DTOs/ports |
| common, Docker/CI conventions, this contract | Shared | Changes require both developers' review |

B must not import A's appointment entities/repositories. A must not import B's token entities/repositories. Shared operations use public module interfaces and DTOs. A later admin summary needs a reviewed queue read interface, not direct token-table access.

## 2. Proposed representation conventions

- JSON field names use camelCase; identifiers are UUID strings. Examples below use fictional IDs.
- Calendar dates use `YYYY-MM-DD`; session times use `HH:mm:ss` and an explicit IANA `timeZone`.
- Event instants use ISO 8601 UTC strings. Business cutoff comparisons use the session's hospital time zone and the agreed boundary rule.
- Money is `{ "amount": "500.00", "currency": "LKR" }`: a decimal string and explicit currency, avoiding binary floating-point values. LKR is an example, not a frozen currency policy.
- Enum values use uppercase names. Booking status, payment status, admission source, and queue lane are distinct fields.
- `hospitalId` identifies scope; it never grants permission. Staff roles/membership and patient ownership are checked server-side.
- Public responses never include private account fields, booking codes, or personal patient information.

Proposed errors follow a Problem Detail shape with a stable `code`, for example:

```json
{
  "type": "about:blank",
  "title": "Session capacity reached",
  "status": 409,
  "detail": "No online places remain in this session.",
  "code": "ONLINE_CAPACITY_FULL"
}
```

401 means unauthenticated, 403 means a disallowed role on an accessible operation, 404 conceals private out-of-scope resources, 409 means a business/state conflict, and 400 means invalid input. Exact error codes and gateway response behaviour must be finalized with the owning developer.

## 3. Developer A REST proposals

| Endpoint | Input | Response | Access / implementation day |
|---|---|---|---|
| `POST /api/auth/register` | `{email, password, displayName}` | Account confirmation DTO | Public patient registration only; Day 3 |
| `POST /api/auth/login` | `{email, password}` | `{accessToken, expiresAt, user}` | Public; Day 3 |
| `GET /api/auth/me` | Bearer authentication | `{userId, roles, hospitalMemberships}` | Authenticated; Day 3 |
| `GET /api/public/hospitals` | None | `HospitalDto[]` | Public; Day 4 |
| `GET /api/public/hospitals/{hospitalId}/departments` | Hospital path | `DepartmentDto[]` | Public; Day 4 |
| `GET /api/public/hospitals/{hospitalId}/doctors` | Hospital path; optional department filter | `DoctorDto[]` | Public; Day 4 |
| `GET /api/public/hospitals/{hospitalId}/doctors/{doctorId}/sessions?date=YYYY-MM-DD` | Hospital/doctor/date | `SessionAvailabilityDto[]` | Public; Day 5 |
| CRUD `/api/admin/hospitals/{hospitalId}/departments` | Department DTO | Department DTO | Authorized HOSPITAL_ADMIN; Day 6 |
| CRUD `/api/admin/hospitals/{hospitalId}/doctor-assignments` | Doctor/department assignment DTO | Assignment DTO | Authorized HOSPITAL_ADMIN; Day 6 |
| CRUD `/api/admin/hospitals/{hospitalId}/sessions` | Session configuration DTO | Session configuration DTO | Authorized HOSPITAL_ADMIN; Day 6 |
| `POST /api/appointments` | `{hospitalId, sessionId}`; `Idempotency-Key` header | `AppointmentDto` | Authenticated PATIENT; Day 8 |
| `GET /api/appointments/me` | Optional hospital filter | Own `AppointmentDto[]` | PATIENT ownership; Day 9 |
| `GET /api/appointments/{appointmentId}` | Appointment path | Own `AppointmentDto` | PATIENT ownership; Day 9 |
| `POST /api/appointments/{appointmentId}/cancel` | Empty body | Updated `AppointmentDto` | Owner, eligible status/cutoff; Day 13 |
| `POST /api/payments/checkout` | `{appointmentId}` | Sandbox checkout fields; never merchant secret | Owner, unexpired pending booking; Day 16 |
| `POST /api/payments/payhere/notify` | Gateway form-urlencoded notification | Gateway-compatible acknowledgement | Signature/data verification; Day 17 |

`HospitalDto`: `{hospitalId, name, timeZone}`. `DepartmentDto`: `{departmentId, hospitalId, name}`. `DoctorDto`: `{doctorId, hospitalId, departmentId, displayName}`. These contain public catalog information only.

`user.hospitalMemberships` is proposed as `[{hospitalId, roles, doctorId?}]`. Resolve whether roles are account-level or membership-level before Day 3; do not infer authorized hospital membership from user-supplied fields.

Session configuration input includes doctor assignment, date/time window, capacities, fee, check-in policy, and state. Consumed counts and next appointment number are server-owned, never arbitrary admin input. Proposed session states are DRAFT/OPEN/CLOSED; names and closure behaviour need agreement before Days 5–6. Closure must not silently cancel reservations or reset capacity.

### Session availability example

```json
{
  "sessionId": "00000000-0000-4000-8000-000000000003",
  "hospitalId": "00000000-0000-4000-8000-000000000001",
  "doctorId": "00000000-0000-4000-8000-000000000002",
  "date": "2026-11-20",
  "startTime": "09:00:00",
  "endTime": "12:00:00",
  "timeZone": "Asia/Colombo",
  "totalCapacity": 20,
  "onlineCapacity": 15,
  "walkInCapacity": 5,
  "onlineRemaining": 1,
  "walkInRemaining": 5,
  "fee": { "amount": "0.00", "currency": "LKR" },
  "checkInOpensAt": "2026-11-20T03:00:00Z",
  "checkInCutoffAt": "2026-11-20T06:00:00Z",
  "state": "OPEN"
}
```

The dates, times, and currency are fictional examples. Remaining counts are snapshots; the booking transaction still rechecks capacity. Never expose `nextNumber` or idempotency records in public availability.

### Appointment DTO shape

```text
appointmentId, hospitalId, doctorId, sessionId,
sessionDate, sessionStartTime, sessionEndTime, timeZone,
appointmentNumber, bookingCode, bookingStatus, paymentStatus,
feeSnapshot {amount, currency}, holdExpiresAt?, checkedInAt?,
reconciliationRequired, manualRefundRequired
```

This DTO is private to the authorized appointment owner. `holdExpiresAt` applies to paid holds; check-in timestamps are absent until arrival. Reconciliation flag names are proposals for later payment work, not implemented refund capabilities. The appointment DTO does not pretend that appointment number is queue position.

Proposed booking statuses: PENDING_PAYMENT, CONFIRMED, CHECKED_IN, CANCELLED, EXPIRED, NO_SHOW. Proposed payment statuses: NOT_REQUIRED, PENDING, PAID, FAILED. A late successful payment may yield booking EXPIRED plus payment PAID plus reconciliationRequired; no capacity is reclaimed automatically.

Booking: new request returns 201; identical replay returns 200 with the original appointment; same key with a different payload returns 409 `IDEMPOTENCY_KEY_REUSED`. The authenticated patient scopes the key. Finalize retention and normalized payload comparison before Day 8. Cancellation either returns the already-cancelled state or an agreed consistent conflict; it never releases capacity twice.

## 4. Queue-facing module ports [A defines, B consumes]

These are proposed conceptual signatures in `booking.api`. Actual Java interfaces are a Day 7 task; walk-in implementation is Day 9 and booked check-in implementation is Day 10.

| Port | Proposed operation | Input / output |
|---|---|---|
| `AppointmentCheckInPort` | `checkIn(command) -> CheckInResult` | Command: authorized actor context, hospitalId, sessionId, bookingCode, operationKey. Result: appointmentId, hospitalId, doctorId, sessionId, appointmentNumber, source=ONLINE, checkedInAt, alreadyCheckedIn |
| `WalkInAdmissionPort` | `admit(command) -> WalkInAdmissionResult` | Command: authorized actor context, hospitalId, sessionId, operationKey. Result: admissionId, hospitalId, doctorId, sessionId, source=WALK_IN, admittedAt, alreadyAdmitted |

Actor context comes from trusted authentication, not an arbitrary actor ID in a public request. Time comes from an injected server `Clock`. Patient identity fields for reception registration require explicit agreement and must stay private; the capacity port needs no diagnosis or priority reason.

Required semantics:

1. B opens one transaction for intake and locks its session queue as agreed below.
2. A's port joins that transaction. A validates hospital/session eligibility and locks/mutates its own records; it must not start a separate transaction.
3. Check-in consumes no new capacity. Walk-in admission increments the walk-in count only after both allocation and total checks.
4. B creates or retrieves exactly one token for the appointment/admission. B owns lane choice, token uniqueness, and priority audit.
5. The transaction commits both modules or rolls back both. A failed token insert must not leave a checked-in booking or a consumed walk-in place.
6. Same operation key/payload reuses the same admission; mismatched payload conflicts. Repeated booked check-in must never produce another token, even with a different key. B owns the intake response replay and appointment/admission-to-token uniqueness.
7. An already-checked-in/admitted result lets B retrieve the existing token through its own records. If the corresponding token is missing, report an invariant failure; do not manufacture a second admission.

Reject wrong hospital/session, unpaid or expired bookings, closed check-in windows, and invalid codes with reviewed errors. Reject a new walk-in admission when its allocation or total capacity is full. Booked check-in uses already reserved capacity and must not be rejected merely because the online allocation is full. Staff cutoff exceptions require an authorized audited path; this draft does not grant an override through a normal patient request.

### Proposed global lock order

```text
B session queue lock (only for queue operations)
    -> A doctor-session capacity/sequence row
    -> A appointment or walk-in admission row
    -> A payment row when applicable
    -> module-specific writes, token event, and outbox rows
```

All writers, including booking/cancel/payment/expiry, must use the same relative order for rows they share. Booking-only operations never acquire B's queue lock. Determine the session first, then lock and revalidate before mutation; do not lock an appointment first and later reverse the order. A/B must review the final implementation order and idempotency contention before Day 7/8. This is a design proposal, not evidence that locks already exist.

## 5. Developer B REST/realtime coordination proposals

B owns the final route names and DTOs. Proposed minimum interfaces for discussion:

| Operation | Example route / shape | Required authorization and outcome |
|---|---|---|
| Physical booked intake | `POST /api/hospitals/{hospitalId}/reception/check-ins` with `{sessionId, bookingCode}` and operation key | Authorized reception/kiosk context; one token via AppointmentCheckInPort |
| Physical walk-in intake | `POST /api/hospitals/{hospitalId}/reception/walk-ins` with `{sessionId}` and operation key | Authorized reception/kiosk context; one admission/token via WalkInAdmissionPort |
| Staff queue snapshot | `GET /api/hospitals/{hospitalId}/sessions/{sessionId}/queue` | Hospital role and doctor assignment where applicable |
| Call Next | `POST /api/hospitals/{hospitalId}/sessions/{sessionId}/call-next` | Authorized assigned DOCTOR or hospital RECEPTIONIST; no second active consultation |
| Booked-appointment tracking | `GET /api/appointments/{appointmentId}/tracking` | Authenticated PATIENT ownership; only permitted tracking fields |
| Walk-in tracking | `GET /api/track/{trackingCredential}` | Unguessable limited-use/expiring credential; only permitted tracking fields |
| Change hint | `{hospitalId, sessionId, version, eventType}` | After commit; no patient identity or booking code |

Staff snapshots may include authorized intake information; public hints cannot. Clients refetch the permitted snapshot when a hint arrives and recover by refetching after reconnect. Reception check-in is distinct from online booking. Booked tracking requires authenticated ownership; walk-in tracking needs a restricted expiring credential, as attached V18-B specifies. Kiosk authentication, tracking lifetime, token-action endpoints, and SWRR tie/empty-lane rules require B's review.

## 6. Review gate and dependencies

- [ ] Both developers accept ownership and the business invariants.
- [ ] Agree field names, ID/time/money formats, role membership, error codes, and idempotency semantics.
- [ ] Agree session states and check-in/cancellation cutoff boundaries before their implementation days.
- [ ] Agree port commands/results, lock order, rollback behaviour, and token replay/uniqueness before Day 7.
- [ ] B confirms reception/doctor/tracking contracts and privacy rules.

B Day 8 may test against a mocked walk-in port; production integration waits for A Day 9. B Day 10 physical booked check-in waits for A Day 10. Day 2 and later work require the preceding A/B versions merged and the user's separate permission. No checkbox is pre-marked as approved.
