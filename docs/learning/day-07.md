# Day 7 — Appointments and queue interfaces

## Interview explanation

A reservation uses one online place. Its appointment number records the order in which the session accepted bookings. If the first patient cancels, the next patient can take that place but receives number 2. The cancelled row remains available for history and retry checks. A queue token comes later, at physical arrival.

## Booking write contract for Day 8

- Resolve the authenticated patient from the server. Use the session ID as the normalized booking payload for the current single-session request. Look up the patient and key before checking current availability. Replay a matching booking, even after closure. A different session for the same key conflicts. Recheck after contention.
- Insert one appointment per statement with id, patient_id, session_id, opaque booking_code and idempotency_key. Use RETURNING to get the assigned number and status. The session determines hospital and doctor. Never log the code.
- V7 locks the session, snapshots the fee and currency, assigns the next number and starts a free confirmation or a 15-minute paid hold. Only an inserted row increments online_consumed and next_number. For a skipped key conflict, retrieve and compare the existing booking. Day 8 must test races and implement HTTP replay and conflict handling.
- Do not increment counters again in Java. V7 also returns the online place once on cancellation or expiry. Check-in and no-show retain the allocation. Late payment on expired bookings requires review and cannot restore the booking.
- Before updating a booking, lock the session first and then the appointment. Validate authorization, timing and payment evidence in the responsible service. A status constraint alone cannot verify a payment.

## Handoff to Dev B

Use the interfaces in `com.qless.backend.booking.api`. Derive AdmissionActor from trusted authentication. Each interface defines its own Command and result record.

| Call | Input after actor, hospitalId and sessionId | Result |
| --- | --- | --- |
| AppointmentCheckInPort.checkIn | bookingCode, operationKey | CheckInResult with appointment number, ONLINE source, checkedInAt and alreadyCheckedIn |
| WalkInAdmissionPort.admit | operationKey | WalkInAdmissionResult with WALK_IN source, admittedAt and alreadyAdmitted |

Both results identify the hospital, doctor, session and appointment or admission. The queue caller starts the transaction and locks the queue first. Spring's MANDATORY propagation requires a transaction on proxied calls. Booking then locks the session before its own records. If token creation fails, both sides must roll back. Implementations and end-to-end rollback tests belong to Days 9 and 10. The Day 7 tests cover signatures, result semantics and transaction annotations only.
