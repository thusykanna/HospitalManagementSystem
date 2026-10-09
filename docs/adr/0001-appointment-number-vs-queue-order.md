# ADR 0001 — Appointment number is separate from live queue order

Task: V01-A. Status: **proposed; awaiting Developer B review**.

## Context

The attached v2 plan books doctor sessions rather than individual fixed time slots. Booking order does not equal physical arrival order. A person with a lower appointment number can be absent while another is ready, and authorized routine priority can affect lane selection.

Using the appointment number as an absolute service sequence would leave the doctor idle for absent patients. Renumbering on cancellation or late arrival would break patients' references and violate the plan's permanent-number rule.

## Decision

Maintain separate concepts:

| Concept | Owner | Purpose |
|---|---|---|
| Appointment number | A booking module | Permanent sequence within a doctor session, assigned atomically at reservation |
| Queue token identity | B queue module | Represents one physically checked-in person and their queue state |
| Queue selection | B queue module | Chooses among eligible waiting tokens under the approved lane rules |

An appointment number is never reused after cancellation or expiry. Booking alone creates no token. A confirmed booked patient's physical check-in joins A's booking mutation and B's token creation in one transaction. Walk-ins use their separate admission source and capacity allocation.

Lane selection uses SWRR only between PRIORITY:3 and APPOINTMENT:2. Ordinary WALK_IN is fallback when neither has eligible waiting tokens. Within APPOINTMENT, choose the lowest eligible appointment number; absence does not reserve a turn or block present people.

## Worked example

| Event | Required result |
|---|---|
| #5 has not arrived; #6 and #7 are checked in | An appointment-lane turn can select #6 |
| #6 is serving; #5 checks in before cutoff | #6 continues; #5 becomes an eligible waiting appointment |
| #6 finishes; an appointment-lane turn is available | Select #5 before #7 if both remain eligible |
| A priority-lane turn occurs first | Select its eligible priority token; #5's number stays unchanged |
| #5 arrives after cutoff | Apply the reviewed cutoff/authorized-exception policy; do not silently admit |

Neither appointment number changes. This is not a promised wall-clock consultation time.

## Consequences

- A owns number allocation, idempotent booking, and capacity; B owns queue state and selection.
- UI copy must distinguish appointment number, session window, and any approximate queue/wait information.
- Queue queries consider checked-in eligible tokens only; absent bookings cannot stall Call Next.
- Priority reassignment moves the existing token and does not create a second capacity admission.
- Cancellation/expiry can leave number gaps while releasing a reservation exactly once.
- Future integration tests must verify late-number reentry, no interruption, and atomic token creation.

## Alternatives rejected by the attached plan

1. Fixed time slots or number-as-exact-time: conflicts with doctor-session booking.
2. Wait indefinitely for the lowest booked number: violates the no-idle rule.
3. Renumber after cancellation or expiry: violates permanent, non-reused numbers.
4. Always convert a late booked patient to WALK_IN: loses the plan's eligible late-number reentry.
5. Add WALK_IN as a third weighted SWRR lane: conflicts with the required fallback policy.

## Review and future validation

Reviewers: Developer A and Developer B, pending. Exact check-in boundaries, staff exceptions, queue tie rules, and port signatures must be agreed before their implementation days.

Future acceptance references: [REQUIREMENTS AC-02, AC-04, AC-06, AC-07](../../REQUIREMENTS.md), [shared port transaction](../CONTRACTS.md).
