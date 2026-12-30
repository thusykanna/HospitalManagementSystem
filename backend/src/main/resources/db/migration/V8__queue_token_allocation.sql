-- Queue numbering is independent of appointment numbers and the V6 event version.
ALTER TABLE doctor_queue_state
    ADD COLUMN last_token_number BIGINT NOT NULL DEFAULT 0 CHECK (last_token_number >= 0);

ALTER TABLE queue_tokens
    ADD COLUMN token_number BIGINT,
    ADD COLUMN arrival_id UUID,
    ADD COLUMN appointment_number INTEGER CHECK (appointment_number > 0);

-- Preserve V6 tokens in their original creation order. Historical tokens have
-- no booking/admission reference, so do not invent one during the upgrade.
WITH numbered AS (
    SELECT t.id, row_number() OVER (PARTITION BY t.session_id ORDER BY e.id, t.id) AS n
    FROM queue_tokens t
    LEFT JOIN token_events e ON e.token_id = t.id AND e.from_status IS NULL
)
UPDATE queue_tokens t SET token_number = numbered.n FROM numbered WHERE t.id = numbered.id;

UPDATE doctor_queue_state q SET last_token_number = counts.last_number
FROM (SELECT session_id, max(token_number) AS last_number
      FROM queue_tokens GROUP BY session_id) counts
WHERE q.session_id = counts.session_id;

ALTER TABLE queue_tokens
    ALTER COLUMN token_number SET NOT NULL,
    ADD CHECK (token_number > 0),
    ADD UNIQUE (session_id, token_number),
    ADD UNIQUE (source, arrival_id),
    ADD CHECK ((source = 'ONLINE' AND (arrival_id IS NULL OR appointment_number IS NOT NULL))
            OR (source = 'WALK_IN' AND appointment_number IS NULL));

-- UPDATE locks exactly one queue row. The number rolls back with the insert.
CREATE FUNCTION allocate_queue_number() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.arrival_id IS NULL THEN
        RAISE EXCEPTION 'New tokens require an arrival reference' USING ERRCODE = '23502';
    END IF;
    UPDATE doctor_queue_state SET last_token_number = last_token_number + 1
    WHERE session_id = NEW.session_id
    RETURNING last_token_number INTO NEW.token_number;
    RETURN NEW;
END;
$$;

CREATE TRIGGER queue_number_on_insert
    BEFORE INSERT ON queue_tokens
    FOR EACH ROW EXECUTE FUNCTION allocate_queue_number();

CREATE TRIGGER queue_allocation_immutable
    BEFORE UPDATE OF token_number, source, arrival_id, appointment_number ON queue_tokens
    FOR EACH ROW WHEN (
        ROW(OLD.token_number, OLD.source, OLD.arrival_id, OLD.appointment_number)
        IS DISTINCT FROM ROW(NEW.token_number, NEW.source, NEW.arrival_id, NEW.appointment_number)
    )
    EXECUTE FUNCTION protect_queue_history();
