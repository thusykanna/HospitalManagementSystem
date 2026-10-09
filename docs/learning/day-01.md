# Day 1 — Understand the design before coding

Task: V01-A. Today's implementation is documentation only. Application features begin on separately approved later days.

## 1. Read the documents in this order

| Document | Learn to explain |
|---|---|
| [REQUIREMENTS.md](../../REQUIREMENTS.md) | What the product must do and which rules always hold |
| [CONTRACTS.md](../CONTRACTS.md) | What data crosses module/API boundaries and who owns it |
| [ADR 0001](../adr/0001-appointment-number-vs-queue-order.md) | Why permanent booking numbers and live queue order are separate |

An invariant is a rule that must remain true after every operation. An API contract names the inputs, outputs, errors, and responsibilities of an operation. A DTO is a data transfer object: the agreed data shape, without exposing database entities. An ADR records a decision, its reason, and consequences.

The examples use fictional data. Proposed DTOs and policy details remain subject to your co-developer's review.

## 2. Booking reserves capacity; arrival creates a token

Imagine one doctor's morning session with 20 total places: 15 online and 5 walk-in. These are the plan's example allocations, not twenty fixed consultation times.

| Action | Online count | Walk-in count | Queue effect |
|---|---|---|---|
| Patient books online | +1 | No change | No token yet |
| That patient physically checks in | No change | No change | Create one APPOINTMENT token |
| Reception admits a walk-in | No change | +1 | Create one WALK_IN token atomically |
| Staff approves routine priority | No change | No change | Move existing token to PRIORITY |
| Eligible online booking is cancelled | -1 once | No change | No new token; number stays retired |

The admission source controls capacity. The lane controls selection. A priority-approved walk-in still consumes a walk-in place.

Idempotency means a repeated request has one business effect. If a network retry repeats the same booking key and payload, it must return the same appointment, not reserve another place.

## 3. Permanent number versus live selection

Booking assigns a permanent session-local number. The queue selects people who have arrived and are eligible. If #5 is absent and #6 is present, #6 can be served. When #5 arrives within the allowed window, #5 can precede #7 at a later appointment-lane turn. #6's current consultation continues uninterrupted.

SWRR balances PRIORITY and APPOINTMENT at 3:2 while both have waiting people. WALK_IN is used only when neither has eligible waiting people. The number rule orders the appointment lane; it does not override a priority-lane turn.

## 4. Your module boundary with Developer B

A owns booking/capacity. B owns tokens and queue actions. B calls `booking.api.AppointmentCheckInPort` or `WalkInAdmissionPort` rather than querying A's repositories.

A transaction groups related changes into one commit or one rollback. Example: B requests booked check-in, A validates and marks it checked in, then B's token insert fails. Both changes must roll back, so the patient is not left checked in without a token. Separate independent transactions would break that guarantee.

Today we describe this rule and its DTOs. Java interfaces, SQL constraints, locks, and implementations belong to later approved tasks.

## 5. Three acceptance walkthroughs

These are future test specifications reviewed as documentation today. No backend test suite exists yet.

### Scenario 1 — Last online place and duplicate request

Given online capacity 15 with 14 places consumed, ten different patients simultaneously request the final place. Exactly one booking succeeds, nine return capacity conflicts, and the online count becomes 15. Only one new appointment number is assigned.

Retry the successful request with the same key and payload: return the original appointment and keep the count at 15. Reuse that key with another session: report a conflict. After eligible cancellation, release one place but never reuse the cancelled number.

Why this matters: a capacity check outside the transaction allows several requests to see the same free place; retries can also reserve duplicate places without idempotency.

Future tests: AC-01 and AC-02; implemented on the booking/concurrency days.

### Scenario 2 — Absent #5 and later arrival

Given #5 absent and #6/#7 checked in, the doctor can select #6 on an appointment-lane turn. #5 arrives before cutoff while #6 serves. After #6 finishes, the next appointment-lane turn selects eligible #5 ahead of #7. No numbers change and no consultation is interrupted.

Why this matters: reservation order alone does not prove physical presence. The queue must remain useful when patients arrive at different times.

Future tests: AC-04, AC-06, and AC-07; exact cutoff boundaries require team review.

### Scenario 3 — Expired paid hold followed by payment

Given a paid booking in PENDING_PAYMENT, its 15-minute hold consumes one online place. Expiry releases that place once and marks the booking EXPIRED. Another patient may reserve the released place.

A valid successful notification for the expired booking arrives later. Record its verified payment outcome and flag manual reconciliation. Keep the booking expired and do not consume another place or create a token. Repeated expiry/notifications must not change capacity again.

Why this matters: a late gateway response is not permission to overbook or revive a reservation. Payment state and booking state describe different facts.

Future tests: AC-08; implemented on the payment/expiry days.

## 6. Explain Day 1 to your co-developer

Use your own words to explain the doctor-session model, separate capacity allocations, permanent appointment numbers, physical check-in, two-lane SWRR with fallback, and the shared transaction. Review the contract's unchecked decisions together; it is not approved just because it is written.

A short interview explanation to practise:

> We reserve capacity in a doctor's session and assign a permanent appointment number. We create a queue token only after physical check-in. The queue serves eligible arrivals, so absent numbers cannot block the doctor. Booking and queue updates cross module interfaces and commit together. Staff priority changes a lane without consuming another admission.

## 7. Interactive learning checkpoint

Question 1 of 5: **Why can appointment #6 be served before #5 without changing either appointment number?**

Answer in your own words in the chat. The remaining questions will be asked one at a time after discussing each answer. Learning completion is pending; the notes do not claim you have already mastered the material.
