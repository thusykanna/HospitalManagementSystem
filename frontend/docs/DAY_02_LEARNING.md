# Day 2 · Follow one request through the frontend

**V02-B** builds on the four Day 1 placeholders. The welcome screen looks
familiar because the change is in how React decides which page to render.

## 1. Trace a click on Doctor

Start in [workspaces.ts](../src/workspaces.ts). The doctor entry pairs
`/doctor` with the required role `DOCTOR`. The `Role` union lets TypeScript
catch a spelling mistake before the app runs.

[App.tsx](../src/App.tsx) creates a single query client for the mounted app.
The provider makes that client's cache available to all routes. A new test
mount gets its own cache, so one test cannot leave a role behind for the next.

The welcome and missing-page routes stay public. Each workspace is nested
under [RoleGuard](../src/components/RoleGuard.tsx). There are two outlets
on the way to a workspace.

```text
/doctor
  RootLayout → keeps the header and footer visible
    Outlet → RoleGuard checks for DOCTOR
      Outlet → WorkspacePage renders the doctor placeholder
```

The guard calls `useQuery`. The query key identifies the cached value.
All four workspaces ask for the same preview roles. That list is fixed for
this preview, so switching workspaces can reuse it.

| Query result | What the visitor sees |
| --- | --- |
| Still waiting | Checking access… |
| HTTP 401 | Please sign in to continue. |
| Roles loaded, DOCTOR missing | An access error |
| Connection failure or server error | A message with a Try again button |
| Roles include DOCTOR | The doctor placeholder |

[RequestFeedback.tsx](../src/components/RequestFeedback.tsx) uses a status
region for loading and an alert for errors. The home link stays available.

## 2. Understand the two sources of data

**Running the app** uses `loadPreviewRoles`, a local function that returns
all four demo roles. There is no HTTP request, sign-in or patient data.

**Running the tests** lets us pass a different `loadRoles` function into
`App`. In [RoleGuard.test.tsx](../src/RoleGuard.test.tsx), one scenario
returns only `PATIENT`. Opening `/doctor` shows an error. Clicking Patient
succeeds. The test checks that the loader ran once, demonstrating cache reuse.

The 401 scenario uses a mocked fetch response for the proposed current-user
URL. It goes through the real client and guard without contacting a server.
The role fixture and its permanent freshness apply only to this local preview.
Before connecting real users, replace the fixture, scope the cache to the
session and hospital, and clear user-specific results when identity changes.
The server must enforce membership, assignment and ownership on each operation.

## 3. Read the JSON client

In [client.ts](../src/api/client.ts), `requestJson<T>` uses a caller-supplied
check to establish the shape of a successful response. The type parameter
`T` describes the result after that check passes. For example, look at
`isHospitalList` in [client.test.ts](../src/api/client.test.ts). An array
with a numeric hospital ID fails the check even if the HTTP status is 200.

A fetch promise can resolve with a 401. The client checks `response.ok` and
uses [errors.ts](../src/api/errors.ts) to translate failures. The HTTP status
wins when the response body disagrees. A problem code stays available to the
caller. Raw server details stay out of the displayed message.

Automatic retries are disabled. Repeating a 401 with the same credentials
would make the same request again. After a connection failure, Try again
runs a fresh query. If navigation cancels a request, the client preserves
the cancellation so it does not appear as a connection failure.

## 4. Practise with the tests

From the frontend directory, run each command as needed.

```sh
npm test -- src/RoleGuard.test.tsx
npm test -- src/api/client.test.ts
npm run dev
```

Before running the first command, predict which page opens when the
loader returns only `PATIENT`. Then find the assertion that proves the
doctor page stayed hidden. In the browser, compare that test with the normal
all-role preview. Open each workspace, refresh `/doctor`, and use the brand
link to return home. The browser Network panel should show no app API calls.

## Review with Developer A

- [ ] Trace one successful route and one failed route together.
- [ ] Confirm the proposed 401, 403, 404 and 409 meanings against
  [the shared contracts](../../docs/CONTRACTS.md).
- [ ] Agree where staff roles and hospital membership come from before live integration.
- [ ] Confirm ownership of registration and discovery screens before Days 3–4.

**Interview practice.** Explain how a completed HTTP request can still be
an error, why a role check can hide a page, and why the server must still
check every request.

Further reading on [the query provider](https://tanstack.com/query/latest/docs/framework/react/reference/QueryClientProvider)
and [retry behavior](https://tanstack.com/query/latest/docs/framework/react/guides/query-retries).
