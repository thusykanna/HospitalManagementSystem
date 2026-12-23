
## Day 3 — Hospital roles

A login token identifies the user. We look up active memberships each time so a removed permission stops working immediately. We check the requested hospital before checking the role. This keeps admin privileges at one hospital from carrying over to another.

### Optional local staff setup

From backend in zsh, with local PostgreSQL running and JWT_SECRET_BASE64 already set, run this once. Choose different passwords of at least 15 characters each, up to 72 UTF-8 bytes. Stop the previous backend first.

```zsh
(
  read -rs "QLESS_ADMIN_PASSWORD?Demo admin password: "
  echo
  read -rs "QLESS_DOCTOR_PASSWORD?Demo doctor password: "
  echo
  export QLESS_ADMIN_PASSWORD QLESS_DOCTOR_PASSWORD
  QLESS_SEED_STAFF=true ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
)
```

The local runner creates admin@example.test and doctor@example.test. Existing emails are skipped to prevent accidental privilege changes. The accounts remain in local PostgreSQL after shutdown. Restart normally without the flag. Use hospital 00000000-0000-4000-8000-000000000001 and doctor 00000000-0000-4000-8000-000000000002 when linking the Day 4 demo catalog.
