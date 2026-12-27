# Day 6 — Hospital administration

## How access works

The signed bearer token identifies the account. Before binding the body, the controller asks HospitalAccessService to load current memberships and require HOSPITAL_ADMIN for the path hospital. Each SQL operation also filters by hospital. Knowing another department's UUID gives no access to it. Doctor assignments describe the public catalog and grant no login privileges.

## API walkthrough

Use a Day 3 admin bearer token with the Day 4 and 5 demo seed. All routes start with `/api/admin/hospitals/{hospitalId}`.

| Collection | Item suffix | POST and PUT body |
| --- | --- | --- |
| departments | /{departmentId} | `{"name":"Cardiology"}` |
| doctor-assignments | /{departmentId}/{doctorId} | departmentId and doctorId |
| sessions | /{sessionId} | Full configuration illustrated below |

GET lists a collection or reads one item. POST creates an item (201). PUT replaces an item's configuration (200). DELETE removes an unused item (204). Use the original assignment IDs in the URL when replacing an assignment. Session responses include sessionId, hospitalId, timeZone, configuration and read-only counters. Send only the configuration object for edits.

```json
{
  "departmentId": "00000000-0000-4000-8000-000000000011",
  "doctorId": "00000000-0000-4000-8000-000000000002",
  "date": "2040-01-15",
  "startTime": "09:00:00",
  "endTime": "12:00:00",
  "totalCapacity": 20,
  "onlineCapacity": 15,
  "walkInCapacity": 5,
  "fee": {"amount":"0.00","currency":"LKR"},
  "checkInOpensAt": "2040-01-15T03:00:00Z",
  "checkInCutoffAt": "2040-01-15T06:00:00Z",
  "state": "OPEN"
}
```

## Why close instead of deleting a booked session?

POST to `sessions/{sessionId}/close` changes only the state to CLOSED. Repeating it is safe. The public listing shows only OPEN sessions. Appointment numbers and consumed counts survive closure.

Updates and deletions lock the session until the transaction ends. If 12 online places are already taken, reducing online capacity to 10 violates the V5 database check and returns 409. Other constraints protect assignments in use and conflicting schedules.

Proposed rules for review include permanent closure and preserving the doctor, department, schedule and check-in window once any places have been used or a number issued. Sessions without history may be deleted. The next booking module must preserve these invariants.

An absent token returns 401, a member with the wrong role gets 403, and missing membership or out-of-scope resources return 404.
