-- Use tomorrow in the hospital's local calendar, independent of the server zone.
WITH demo AS (
    SELECT id, time_zone, (CURRENT_TIMESTAMP AT TIME ZONE time_zone)::date + 1 AS day
    FROM hospitals WHERE id = '00000000-0000-4000-8000-000000000001'
)
INSERT INTO doctor_sessions (
    id, hospital_id, department_id, doctor_id, session_date, start_time, end_time,
    time_zone, total_capacity, online_capacity, walk_in_capacity, fee_amount, currency,
    check_in_opens_at, check_in_cutoff_at, state
)
SELECT '00000000-0000-4000-8000-000000000021', id,
       '00000000-0000-4000-8000-000000000011', '00000000-0000-4000-8000-000000000002',
       day, TIME '09:00', TIME '12:00', time_zone, 20, 15, 5, 0, 'LKR',
       (day + TIME '08:30') AT TIME ZONE time_zone,
       (day + TIME '11:30') AT TIME ZONE time_zone, 'OPEN'
FROM demo
ON CONFLICT (id) DO NOTHING;
