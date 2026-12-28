# Day 06 B — Trace one queue token

A booking reserves capacity. A queue token represents a physical arrival.
Day 06 starts with a token that already exists. The tests supply two fictional
tokens so you can study their lifecycle before implementing admission.

## 1. Predict the next state

Open [TokenStatus.java](../../backend/src/main/java/com/qless/backend/queue/TokenStatus.java).
Cover the switch and predict the result of each move.

| Current state | Allowed next state | Meaning |
| --- | --- | --- |
| WAITING | CALLED | Staff called the selected token. |
| CALLED | SERVING or NO_SHOW | The consultation starts or the person missed the call. |
| SERVING | COMPLETED | The consultation finished. |
| COMPLETED or NO_SHOW | None in Day 06 | Any reactivation policy needs team review. |

Try `WAITING → SERVING`. Skipping the call fails. Calling the same token
twice also fails. A queue no-show affects a checked-in token only. It leaves
the appointment record and reserved capacity alone.

## 2. Follow the database writes

Open [V6](../../backend/src/main/resources/db/migration/V6__create_queue_tables.sql)
and the [test fixture](../../backend/src/test/resources/queue/fixture.sql).

- `doctor_queue_state` has one row per initialized doctor session. Its primary
  key links to Developer A's existing session, which identifies the hospital
  and doctor. It also provides a row to lock and a version counter.
- `queue_tokens` holds the current state. Source describes admission and
  lane describes scheduling. The partial unique index covers only CALLED
  and SERVING, allowing many waiting tokens and at most one active token.
- `token_events` records each change with the old and new states, actor and
  server timestamp. The trigger records the initial WAITING event and
  increments the session version for each event. Read one token's events
  in ID order. Database triggers reject updates and deletes of history.

The fixture starts with two waiting tokens, so the version starts at 2.
Call the first token, start the consultation and complete it. The session
version becomes 5. The first token has four events, including its creation.
The second still has one. Find these assertions in
[QueueTransitionTests](../../backend/src/test/java/com/qless/backend/QueueTransitionTests.java).

## 3. Trace a request through the service

Read [QueueTransitionService.java](../../backend/src/main/java/com/qless/backend/queue/QueueTransitionService.java)
from top to bottom.

1. The caller supplies a verified principal. The service reloads the account
   and hospital membership. A receptionist can call. Only the assigned doctor
   can start, complete or mark a missed call. The assigned doctor can also call.
2. Lock the queue row for this hospital and session. A second writer must wait.
   Then read the selected token under a row lock to see its current state.
3. Check the transition and the single-active-token rule. Invalid moves raise
   HTTP 409. The MVC test uses a test-only controller and the application's
   existing exception handler. No production queue endpoint is exposed.
4. Write the new status, actor and time from the injected clock. PostgreSQL
   appends the audit event and increments the version in the same transaction.
   Rolling back the transaction removes all those changes together.

Java gives a clear conflict response. The SQL constraint also protects the
database against invalid status writes. Keep both rules aligned when changing
the lifecycle. The service belongs behind server-side selection and admission.
It does not choose who goes next or allocate token codes.

## 4. Run and review

From the repository root with Java 25, run the enum tests first. The database
tests require Docker and use disposable PostgreSQL 16 containers.

```sh
cd backend
./mvnw -Dtest=TokenStatusTests test
JWT_SECRET_BASE64="$(openssl rand -base64 32)" ./mvnw -Dtest=QueueTransitionTests test
JWT_SECRET_BASE64="$(openssl rand -base64 32)" ./mvnw test
```

- [ ] Explain why the [enum tests](../../backend/src/test/java/com/qless/backend/queue/TokenStatusTests.java)
      check five current states against five possible targets.
- [ ] Trace the skipped-call test and explain why version 2 stays unchanged.
- [ ] Compare a wrong-hospital 404, a disallowed-role 403 and a state conflict 409.
- [ ] Confirm the session reference and lock order with Developer A. Review
      missed-call policy before adding reactivation or recall.
- [ ] Confirm V6 is free on the latest main before merge. If another developer
      needs this number, agree on order before applying either migration to a
      persistent database. Never renumber an already shared or applied migration.
- [ ] Run the backend suite explicitly. The current GitHub workflow checks the frontend.

## Interview explanation

“I used an enum to express the allowed moves and a transaction to lock one
session’s queue before reading the current token. A partial unique index keeps
two consultations from becoming active in the same queue. An audit trigger
records every successful move, and an invalid move returns a conflict without
creating a misleading event.”

## Pull request draft

**V06-B — Queue schema and token state machine**

Adds three queue tables, a guarded transition service and transactional status
history. Covers valid and invalid moves, HTTP 409 mapping, actor permissions,
hospital isolation, audit protections and rollback. No appointment changes,
token allocation, scheduler or production queue endpoints.
