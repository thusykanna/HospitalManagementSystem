# Day 07 B — Follow one arrival through the queue

Suppose appointment 12 is the first patient to check in. A walk-in arrives
next. Later, the receptionist retries the first check-in after losing a response.

| Action | Token code | Last number | Queue version |
| --- | --- | --- | --- |
| Check in appointment 12 | Q-1 | 1 | 1 |
| Admit the walk-in | Q-2 | 2 | 2 |
| Call the first token | Q-1 | 2 | 3 |
| Retry the first check-in | Q-1, now CALLED | 2 | 3 |

The UUID identifies a token across the system. The display code starts at
`Q-1` in each doctor session. It identifies a token inside that session only.
It cannot authorize tracking, determine service order or replace the permanent
appointment number. The V6 version counts events, so it changes on a call.
The V8 counter advances only when allocating a new number.

## Read the code in order

1. Start with [Developer A's handoff](day-07.md#handoff-to-dev-b). A port is
   a Java interface through which one module asks another to do work. The
   appointment port returns an appointment ID. The walk-in port returns an
   admission ID. Both return the hospital, session, doctor, arrival time and
   whether the operation already happened.
2. Read [QueueAdmission](../../backend/src/main/java/com/qless/backend/queue/api/QueueAdmission.java).
   The request carries the hospital, session and operation key. The response
   carries the token UUID, session, display code and current state. The actor
   comes from the verified principal. The booking code stays out of the token.
3. Trace [QueueTokenAllocator](../../backend/src/main/java/com/qless/backend/queue/QueueTokenAllocator.java).
   Spring opens one transaction. Check the receptionist's membership, initialize
   the queue row if missing, then lock it with `FOR UPDATE`. Only then invoke
   the appropriate port. Its `MANDATORY` transaction policy requires the
   caller's transaction when accessed through Spring. Day 07 passes mocks
   directly and leaves the concrete port implementations for later days.
4. Verify the result belongs to the locked hospital, doctor and session.
   An existing token for the same source and arrival returns its current
   state. A replay without a token indicates inconsistent data and fails.
   The operation key goes to the port. The port owns the decision about a
   repeated key with a different payload.
5. Read [V8](../../backend/src/main/resources/db/migration/V8__queue_token_allocation.sql).
   A new token gets a UUID from Java. PostgreSQL increments one queue row and
   returns its new number in a BEFORE INSERT trigger. A unique constraint on
   session and number prevents duplicates. Another constraint covers source
   and arrival ID. V6 then records WAITING and advances the event version.
   A failed insert rolls the counter and other transaction writes back.

## Why simultaneous requests work

Imagine two receptionists entering the first arrivals at once. Both requests
can try to initialize the same queue. Its primary key and `ON CONFLICT DO
NOTHING` ensure a single row. A transaction holding that row lock can safely
finish its port call and insert before the other transaction continues.
A second session has its own row and starts its own sequence.

Read the [allocator tests](../../backend/src/test/java/com/qless/backend/QueueTokenAllocatorTests.java).
Find `race`. The barrier releases four worker threads together. Each calls
the Spring service in a separate transaction. Four different arrivals must get
four distinct IDs and the set Q-1 through Q-4. Four attempts for one arrival
must get a single token and a single initial event. No assertion depends on
which worker wins.

## Run and review

From the repository root, start Docker Desktop and use JDK 25. These commands
use the Maven wrapper, a temporary signing key and disposable PostgreSQL 16
databases. Remove `-o` on a machine that needs to download Maven dependencies.

```sh
cd backend
export JWT_SECRET_BASE64="$(openssl rand -base64 32)"
./mvnw -B -ntp -o -Dtest=QueueTokenAllocatorTests,QueueAllocationMigrationTests test
./mvnw -B -ntp -o test
```

- [ ] Trace the original check-in and its retry with a different operation key.
- [ ] Explain why a failed token insert must also roll back the counter.
- [ ] Review the [upgrade test](../../backend/src/test/java/com/qless/backend/QueueAllocationMigrationTests.java).
      It inserts two tokens at V7 and checks that V8 preserves their history.
      Older tokens receive display numbers in initial event order. Their
      missing admission references remain unknown.
- [ ] Confirm the `Q-1` format and V8 migration slot with Developer A before
      merge. Never renumber a migration already applied to a shared database.
- [ ] Agree on lock order, replay semantics and the rollback test to run when
      real booking implementations become available.

## Interview explanation

“I used a UUID for identity and a separate counter for each doctor's session.
I locked the queue before calling the booking interface and reused the token
when an arrival was replayed. I tested both simultaneous new arrivals and
retries against PostgreSQL, and verified that a failed insert rolls back the
counter.”

## Pull request draft

**V07-B — Queue admission design and token allocator**

Adds the internal queue request and result records, a transactional allocator
and Flyway V8. Exercises the merged booking interfaces with mocks. Covers
concurrency, repeat calls, state transitions, rollback and upgrading existing
queues. No HTTP endpoints or changes to Developer A's booking tables.
