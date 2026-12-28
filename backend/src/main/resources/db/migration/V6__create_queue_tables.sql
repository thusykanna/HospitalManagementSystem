-- A doctor session already identifies the hospital and doctor. Keep one lock
-- and one monotonic change counter per session, independent of booking capacity.
CREATE TABLE doctor_queue_state (
    session_id UUID PRIMARY KEY REFERENCES doctor_sessions(id),
    version BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0)
);

CREATE TABLE queue_tokens (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES doctor_queue_state(session_id),
    source VARCHAR(12) NOT NULL CHECK (source IN ('ONLINE', 'WALK_IN')),
    lane VARCHAR(12) NOT NULL CHECK (lane IN ('APPOINTMENT', 'WALK_IN', 'PRIORITY')),
    status VARCHAR(12) NOT NULL DEFAULT 'WAITING'
        CHECK (status IN ('WAITING', 'CALLED', 'SERVING', 'COMPLETED', 'NO_SHOW')),
    changed_by UUID NOT NULL REFERENCES users(id),
    changed_at TIMESTAMPTZ NOT NULL CHECK (isfinite(changed_at)),
    CHECK (lane = 'PRIORITY' OR (source = 'ONLINE' AND lane = 'APPOINTMENT')
                            OR (source = 'WALK_IN' AND lane = 'WALK_IN'))
);

CREATE INDEX queue_tokens_by_session ON queue_tokens (session_id, status);
CREATE UNIQUE INDEX queue_one_active_per_session ON queue_tokens (session_id)
    WHERE status IN ('CALLED', 'SERVING');

CREATE TABLE token_events (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    token_id UUID NOT NULL REFERENCES queue_tokens(id),
    from_status VARCHAR(12),
    to_status VARCHAR(12) NOT NULL,
    actor_id UUID NOT NULL REFERENCES users(id),
    occurred_at TIMESTAMPTZ NOT NULL,
    CHECK (CASE
        WHEN from_status IS NULL THEN to_status = 'WAITING'
        WHEN from_status = 'WAITING' THEN to_status = 'CALLED'
        WHEN from_status = 'CALLED' THEN to_status IN ('SERVING', 'NO_SHOW')
        WHEN from_status = 'SERVING' THEN to_status = 'COMPLETED'
        ELSE FALSE
    END)
);

CREATE INDEX token_events_history ON token_events (token_id, id);

-- History is append-only. A token's session determines the hospital and
-- doctor for all of its events, so that association must remain stable.
CREATE FUNCTION protect_queue_history() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Queue history cannot be rewritten' USING ERRCODE = '23514';
END;
$$;

CREATE TRIGGER token_events_append_only
    BEFORE UPDATE OR DELETE ON token_events
    FOR EACH ROW EXECUTE FUNCTION protect_queue_history();

CREATE TRIGGER queue_session_immutable
    BEFORE UPDATE OF session_id ON queue_tokens
    FOR EACH ROW WHEN (OLD.session_id IS DISTINCT FROM NEW.session_id)
    EXECUTE FUNCTION protect_queue_history();

-- Record initial WAITING and every transition in the same transaction as the
-- write. An invalid event fails its parent statement, including direct SQL.
CREATE FUNCTION record_queue_status() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO token_events (token_id, from_status, to_status, actor_id, occurred_at)
    VALUES (NEW.id, OLD.status, NEW.status, NEW.changed_by, NEW.changed_at);

    UPDATE doctor_queue_state SET version = version + 1 WHERE session_id = NEW.session_id;
    RETURN NEW;
END;
$$;

CREATE TRIGGER queue_status_audit
    AFTER INSERT OR UPDATE OF status ON queue_tokens
    FOR EACH ROW EXECUTE FUNCTION record_queue_status();
