-- The session identifies the hospital and doctor. The authenticated patient
-- and this operation's key identify one booking request across all sessions.
CREATE TABLE appointments (
    id UUID PRIMARY KEY,
    patient_id UUID NOT NULL REFERENCES patient_accounts(user_id),
    session_id UUID NOT NULL REFERENCES doctor_sessions(id),
    appointment_number INTEGER NOT NULL CHECK (appointment_number > 0),
    booking_code TEXT NOT NULL UNIQUE CHECK (btrim(booking_code) <> ''),
    idempotency_key TEXT NOT NULL CHECK (btrim(idempotency_key) <> ''),
    booking_status VARCHAR(20) NOT NULL CHECK (booking_status IN
        ('PENDING_PAYMENT', 'CONFIRMED', 'CHECKED_IN', 'CANCELLED', 'EXPIRED', 'NO_SHOW')),
    payment_status VARCHAR(16) NOT NULL CHECK (payment_status IN
        ('NOT_REQUIRED', 'PENDING', 'PAID', 'FAILED')),
    fee_amount NUMERIC(12,2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT statement_timestamp() CHECK (isfinite(created_at)),
    hold_expires_at TIMESTAMPTZ,
    checked_in_at TIMESTAMPTZ,
    reconciliation_required BOOLEAN NOT NULL DEFAULT FALSE,
    manual_refund_required BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (session_id, appointment_number),
    UNIQUE (patient_id, idempotency_key),
    CHECK ((fee_amount = 0 AND payment_status = 'NOT_REQUIRED' AND hold_expires_at IS NULL)
        OR (fee_amount > 0 AND payment_status <> 'NOT_REQUIRED'
            AND hold_expires_at IS NOT NULL AND hold_expires_at = created_at + INTERVAL '15 minutes')),
    CHECK (booking_status NOT IN ('CONFIRMED', 'CHECKED_IN', 'NO_SHOW')
        OR payment_status IN ('NOT_REQUIRED', 'PAID')),
    CHECK (booking_status <> 'PENDING_PAYMENT' OR payment_status IN ('PENDING', 'FAILED')),
    CHECK (booking_status <> 'EXPIRED' OR fee_amount > 0),
    CHECK (booking_status NOT IN ('EXPIRED', 'CANCELLED')
        OR payment_status <> 'PAID' OR reconciliation_required OR manual_refund_required),
    CHECK ((booking_status = 'CHECKED_IN') = (checked_in_at IS NOT NULL)),
    CHECK (checked_in_at IS NULL OR (isfinite(checked_in_at) AND checked_in_at >= created_at))
);

CREATE INDEX appointments_patient_history ON appointments (patient_id, created_at DESC);
CREATE INDEX appointments_pending_expiry ON appointments (hold_expires_at)
    WHERE booking_status = 'PENDING_PAYMENT';

CREATE FUNCTION prepare_appointment() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    slot doctor_sessions%ROWTYPE;
BEGIN
    SELECT * INTO STRICT slot FROM doctor_sessions WHERE id = NEW.session_id FOR UPDATE;
    IF slot.state <> 'OPEN' THEN
        RAISE EXCEPTION 'Session is not open' USING ERRCODE = '23514';
    END IF;
    NEW.appointment_number := slot.next_number;
    NEW.fee_amount := slot.fee_amount;
    NEW.currency := slot.currency;
    IF slot.fee_amount = 0 THEN
        NEW.booking_status := 'CONFIRMED';
        NEW.payment_status := 'NOT_REQUIRED';
        NEW.hold_expires_at := NULL;
    ELSE
        NEW.booking_status := 'PENDING_PAYMENT';
        NEW.payment_status := 'PENDING';
        NEW.hold_expires_at := NEW.created_at + INTERVAL '15 minutes';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER appointment_prepare BEFORE INSERT ON appointments
    FOR EACH ROW EXECUTE FUNCTION prepare_appointment();

CREATE FUNCTION protect_appointment() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'Keep appointment history' USING ERRCODE = '23514';
    END IF;
    IF ROW(NEW.id, NEW.patient_id, NEW.session_id, NEW.appointment_number, NEW.booking_code,
           NEW.idempotency_key, NEW.fee_amount, NEW.currency, NEW.created_at, NEW.hold_expires_at)
       IS DISTINCT FROM
       ROW(OLD.id, OLD.patient_id, OLD.session_id, OLD.appointment_number, OLD.booking_code,
           OLD.idempotency_key, OLD.fee_amount, OLD.currency, OLD.created_at, OLD.hold_expires_at)
    THEN
        RAISE EXCEPTION 'Immutable appointment fields' USING ERRCODE = '23514';
    END IF;
    IF NEW.booking_status <> OLD.booking_status AND NOT (
        (OLD.booking_status = 'PENDING_PAYMENT' AND NEW.booking_status IN ('CONFIRMED','CANCELLED','EXPIRED'))
        OR (OLD.booking_status = 'CONFIRMED' AND NEW.booking_status IN ('CHECKED_IN','CANCELLED','NO_SHOW'))
    ) THEN
        RAISE EXCEPTION 'Invalid booking transition' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER appointment_history BEFORE UPDATE OR DELETE ON appointments
    FOR EACH ROW EXECUTE FUNCTION protect_appointment();

-- Only successful inserts consume a place, including when ON CONFLICT skips
-- a duplicate. V5 capacity checks roll back the entire statement on overflow.
-- Update callers must lock the session before the appointment.
CREATE FUNCTION account_online_place() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        UPDATE doctor_sessions SET online_consumed = online_consumed + 1,
            next_number = next_number + 1 WHERE id = NEW.session_id;
    ELSIF NEW.booking_status IN ('CANCELLED','EXPIRED') AND OLD.booking_status <> NEW.booking_status THEN
        UPDATE doctor_sessions SET online_consumed = online_consumed - 1 WHERE id = NEW.session_id;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER appointment_capacity AFTER INSERT OR UPDATE OF booking_status ON appointments
    FOR EACH ROW EXECUTE FUNCTION account_online_place();
