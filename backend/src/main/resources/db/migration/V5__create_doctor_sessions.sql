ALTER TABLE hospitals ADD CONSTRAINT hospitals_id_zone UNIQUE (id, time_zone);

CREATE TABLE doctor_sessions (
    id UUID PRIMARY KEY,
    hospital_id UUID NOT NULL,
    department_id UUID NOT NULL,
    doctor_id UUID NOT NULL,
    session_date DATE NOT NULL CHECK (isfinite(session_date)),
    start_time TIME(0) NOT NULL,
    end_time TIME(0) NOT NULL,
    time_zone VARCHAR(80) NOT NULL,
    total_capacity INT NOT NULL CHECK (total_capacity > 0),
    online_capacity INT NOT NULL CHECK (online_capacity >= 0),
    walk_in_capacity INT NOT NULL CHECK (walk_in_capacity >= 0),
    online_consumed INT NOT NULL DEFAULT 0 CHECK (online_consumed BETWEEN 0 AND online_capacity),
    walk_in_consumed INT NOT NULL DEFAULT 0 CHECK (walk_in_consumed BETWEEN 0 AND walk_in_capacity),
    next_number INT NOT NULL DEFAULT 1 CHECK (next_number > 0),
    fee_amount NUMERIC(12,2) NOT NULL CHECK (fee_amount >= 0 AND fee_amount <> 'NaN'),
    currency VARCHAR(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    check_in_opens_at TIMESTAMPTZ NOT NULL CHECK (isfinite(check_in_opens_at)),
    check_in_cutoff_at TIMESTAMPTZ NOT NULL,
    state VARCHAR(10) NOT NULL DEFAULT 'DRAFT' CHECK (state IN ('DRAFT', 'OPEN', 'CLOSED')),

    FOREIGN KEY (hospital_id, department_id, doctor_id)
        REFERENCES doctor_assignments (hospital_id, department_id, doctor_id),
    FOREIGN KEY (hospital_id, time_zone) REFERENCES hospitals (id, time_zone),
    CHECK (online_capacity <= total_capacity - walk_in_capacity),
    CHECK (start_time < end_time AND end_time < TIME '24:00'),
    CHECK (check_in_opens_at < check_in_cutoff_at),
    CHECK (check_in_opens_at <= ((session_date + start_time) AT TIME ZONE time_zone)),
    CHECK (check_in_cutoff_at <= ((session_date + end_time) AT TIME ZONE time_zone))
);

CREATE INDEX sessions_public_lookup
    ON doctor_sessions (hospital_id, doctor_id, session_date, start_time) WHERE state = 'OPEN';

-- Reject unknown zones and nonexistent local times during a daylight-saving gap.
CREATE FUNCTION validate_session_zone() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_timezone_names WHERE name = NEW.time_zone)
       OR ((NEW.session_date + NEW.start_time) AT TIME ZONE NEW.time_zone) AT TIME ZONE NEW.time_zone
            <> NEW.session_date + NEW.start_time
       OR ((NEW.session_date + NEW.end_time) AT TIME ZONE NEW.time_zone) AT TIME ZONE NEW.time_zone
            <> NEW.session_date + NEW.end_time THEN
        RAISE EXCEPTION 'Invalid session zone or local time' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER session_zone_check
    BEFORE INSERT OR UPDATE OF session_date, start_time, end_time, time_zone ON doctor_sessions
    FOR EACH ROW EXECUTE FUNCTION validate_session_zone();

-- A closed singleton UUID range overlaps only the same doctor. Both keys use
-- PostgreSQL's native GiST range support, including under concurrent inserts.
CREATE TYPE session_doctor_range AS RANGE (subtype = uuid);

ALTER TABLE doctor_sessions ADD CONSTRAINT doctor_sessions_no_overlap
    EXCLUDE USING gist (
        session_doctor_range(doctor_id, doctor_id, '[]') WITH &&,
        tstzrange((session_date + start_time) AT TIME ZONE time_zone,
                  (session_date + end_time) AT TIME ZONE time_zone, '[)') WITH &&
    );
