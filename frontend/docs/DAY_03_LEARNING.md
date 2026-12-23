# Day 3 — From a sign-in form to a protected page

Start with the [local setup](../README.md#run-locally). Open the browser's
Network panel and filter for `/api/auth`. Use fictional details and keep
passwords, request bodies and bearer tokens out of screenshots.

## Follow one patient through the app

1. Open `/patient` while signed out. [RoleGuard](../src/components/RoleGuard.tsx)
   redirects to `/login` and remembers the requested path. Choose **Create a
   patient account**. [AuthPage](../src/pages/AuthPage.tsx) checks the password
   before sending the form. Try a short password. You should see an error and
   no registration request. A valid password needs at least 15 Unicode code
   points and at most 72 UTF-8 bytes. An emoji may take four bytes.
2. Register. [The auth API](../src/api/auth.ts) sends `POST /api/auth/register`
   through the Day 2 [JSON client](../src/api/client.ts). A successful response
   has status 201 and account details. The form returns you to sign-in because
   the server issues a token only when you log in.
3. Sign in. `POST /api/auth/login` returns a token, expiry and user.
   [useSession](../src/useSession.ts) puts the user in TanStack Query's
   in-memory cache. [App](../src/App.tsx) checks that the remembered path is
   allowed. Otherwise it selects the first available workspace or the home page.
4. Reload. The in-memory cache is gone. The tab keeps the access token and
   expiry in `sessionStorage`. The app sends `GET /api/auth/me` with a bearer
   token and waits for the current roles before showing a workspace. This
   process of rebuilding state is called hydration. The app also checks again
   when you return to the tab. A 401 clears the session. A connection failure
   shows a retry button and keeps the workspace hidden.
5. Visit `/doctor` as the patient. You should see an access message and a link
   to your patient workspace. Sign out and revisit `/patient`. You should land
   on the sign-in page again.

## Where permissions come from

Authentication answers “Who signed in?” Authorization answers “Can this user
perform this action at this hospital?” The patient role belongs to the user.
Staff roles belong to a specific hospital membership. For example, someone
who is a doctor at hospital A and a receptionist at hospital B should lose
the doctor link when switching to B. The picker uses the hospital IDs that
the API supplies and defaults to the first membership on reload.

Navigation and direct URL checks share the same allowed workspace list.
The server still has to enforce access on every protected request.
See [Developer A's staff setup and role notes](../../docs/learning/day-03.md).

## What sign-out does

Sign-out clears this tab's saved session, selected hospital and query cache.
That prevents the next user from seeing the previous user's cached data.
Scripts running on the same origin can read the token in session storage.
The current API has no logout endpoint. A copied token can remain valid until
its expiry, currently 15 minutes after login.

## Review with Developer A

Run these from the repository root.

```sh
npm --prefix frontend test
npm --prefix frontend run lint
npm --prefix frontend run build
```

- [ ] Trace the registration, login and reload requests in [App tests](../src/App.test.tsx).
- [ ] Compare an invalid password, a duplicate registration and a network outage.
      Check that the UI gives useful guidance without displaying raw responses.
- [ ] Read [the guard tests](../src/RoleGuard.test.tsx) and explain why the same
      person can see different links at different hospitals.
- [ ] Repeat the patient walkthrough and verify a locally seeded staff login.

## Interview practice

“I used the user returned by login to open the right workspace immediately.
After a reload, I asked the server for current memberships before rendering a
protected page. I tested direct links as well as navigation because hiding
a link alone still leaves the URL accessible.”

## Pull request draft

**V03-B — Register/login screens**

Connects registration and sign-in to the Day 3 API. Restores sessions with
`/me`, filters workspaces by hospital membership, handles failed requests and
clears local session data on sign-out. Includes frontend tests and a manual
browser walkthrough. No backend changes or new dependencies.
