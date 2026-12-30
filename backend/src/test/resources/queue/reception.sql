-- Only loaded into the allocator test container.
INSERT INTO users (id, email, password_hash, display_name)
VALUES ('10000000-0000-4000-8000-000000000007', 'desk7@example.test', 'unused', 'Test receptionist');

INSERT INTO hospital_memberships (user_id, hospital_id, role)
VALUES ('10000000-0000-4000-8000-000000000007', '00000000-0000-4000-8000-000000000001', 'RECEPTIONIST');

-- Another session for the same doctor on the following day.
INSERT INTO doctor_sessions (id, hospital_id, department_id, doctor_id, session_date,
    start_time, end_time, time_zone, total_capacity, online_capacity, walk_in_capacity,
    fee_amount, currency, check_in_opens_at, check_in_cutoff_at, state)
SELECT '00000000-0000-4000-8000-000000000022', hospital_id, department_id, doctor_id,
    session_date + 1, start_time, end_time, time_zone, total_capacity, online_capacity, walk_in_capacity,
    fee_amount, currency, check_in_opens_at + interval '1 day', check_in_cutoff_at + interval '1 day', state
FROM doctor_sessions WHERE id = '00000000-0000-4000-8000-000000000021';
