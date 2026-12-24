# Day 4 — Public hospital catalog

## Interview explanation

A doctor has one identity and can work in several hospitals. Each assignment links that identity to a hospital and department. PostgreSQL checks the hospital and department together against a unique pair in departments. Checking two unrelated IDs separately would allow a valid department from the wrong hospital.

The catalog answers where a doctor works. Day 3 memberships answer which staff actions an account can perform. Adding an assignment grants no account privileges. Public queries select only the fields in the DTOs, so an administrator sees the same public response as an anonymous visitor.

## Local walkthrough

Start local PostgreSQL and set JWT_SECRET_BASE64 as for Day 3. From backend, run the following once.

```sh
QLESS_SEED_CATALOG=true ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

The sample data persists. Omit the flag on later starts. Lakeview Hospital and Demo Doctor reuse the Day 3 staff IDs. Both hospitals use Asia/Colombo for this demo.

In another terminal, list the hospitals and compare Lakeview's full doctor list with Cardiology.

```sh
root=http://localhost:8080/api/public/hospitals
lake=$root/00000000-0000-4000-8000-000000000001
curl "$root"
curl "$lake/departments"
curl "$lake/doctors"
curl "$lake/doctors?departmentId=00000000-0000-4000-8000-000000000011"
```

The last request returns only Demo Doctor. Replace the final 11 with 13 to request Riverside's department under Lakeview. The result is an empty list. An unknown hospital returns 404 and a malformed UUID returns 400.
