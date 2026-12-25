# Day 5 — Doctor sessions and availability

## Interview explanation

A session is a block of time with separate online and walk-in admission limits. A session with 15 online places and 14 online admissions has one online place left. Checking in an existing booking does not use another place. The public count is a snapshot. The booking transaction must check capacity again while holding the session lock.

Each session references a specific doctor assignment and the hospital's time zone. PostgreSQL converts both ends to instants before comparing schedules across hospitals. The exclusion constraint rejects two rows when both the doctor and time ranges overlap. A single-value UUID range lets the native GiST index compare doctors without an extension. The end instant is excluded, so adjacent sessions are valid.

## Try the demo

With local PostgreSQL running and JWT_SECRET_BASE64 set, start the backend from backend/ with the Day 4 seed flag.

```sh
QLESS_SEED_CATALOG=true ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

The first session seed creates a free Lakeview session for tomorrow in Asia/Colombo. Repeating the seed preserves the original date and counts. On macOS, run this in another terminal on the day you first seed it.

```sh
day=$(TZ=Asia/Colombo date -v+1d +%F)
hospital=00000000-0000-4000-8000-000000000001
doctor=00000000-0000-4000-8000-000000000002
curl "http://localhost:8080/api/public/hospitals/$hospital/doctors/$doctor/sessions?date=$day"
```

Expect 09:00–12:00 local time, 20 total, 15 online and 5 walk-in. The response omits internal counters and the next appointment number.

## Decisions for review

- Allocations may sum to less than total capacity. Unallocated places are unavailable to both sources.
- Only OPEN sessions appear. All states reserve the doctor's time until the team agrees on closure semantics.
- Check-in opens by session start and ends no later than session end. The exact admission boundary and staff overrides remain open for later work.
