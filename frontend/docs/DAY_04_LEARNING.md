# Day 04 — How a patient finds a doctor

Your goal is to explain why a doctor profile still shows the right hospital
after a page refresh or a switch between two departments with the same name.

## 1. Walk through the real app

Follow the [local setup](../README.md#run-locally). For sample data, start
the backend once with the catalog flag in [Developer A’s walkthrough](../../docs/learning/day-04.md).
Open **Find a doctor** from the sign-in page. In the browser Network panel,
filter requests by `/api/public/hospitals`.

| Action | What to look for |
| --- | --- |
| Open the directory | A GET request lists Lakeview and Riverside. |
| Type `lake` | The list shrinks to one hospital. Typing filters the loaded data locally. |
| Choose Lakeview Hospital | A GET request loads departments for Lakeview’s ID. |
| Choose General Medicine | The doctors request includes Lakeview’s ID in the path and the department ID in the query string. |
| Open Dr. Nila Silva | The profile combines information already returned by the three lists. |
| Refresh the profile | The URL still identifies all three selections. The app rebuilds the profile by loading the lists in order. |
| Choose Hospitals, then Riverside and General Medicine | The demo catalog now shows Dr. Ravi Kumar. Compare the two department IDs. |

## 2. Trace the code in this order

1. [App.tsx](../src/App.tsx) maps the public URLs to `DiscoveryPage`.
   The protected `/patient` route also opens the directory after sign-in.
   The public routes contain only catalog information.
2. [catalog.ts](../src/api/catalog.ts) describes each response with a
   TypeScript interface. The Day 2 client uses a type guard to check the JSON
   at runtime. Look for the two equality checks in `getDoctors`. If a response
   contains an assignment from a different hospital or department, the client
   rejects it. Spring Boot is responsible for enforcing the scope of each query.
3. [DiscoveryPage.tsx](../src/pages/DiscoveryPage.tsx) reads the IDs with
   `useParams()`. Find the three calls to `useQuery`. React calls the hooks in
   the same order on every render. TanStack Query's `skipToken` holds a request
   until the previous list confirms its parent selection.
4. In the same file, follow `Directory` and `DirectoryCard`. The search box
   stores temporary input in `useState`. A change of path remounts the list
   using `key={pathname}`, so a hospital search cannot hide the next page's
   departments. Links keep selections in the URL.
5. [DiscoveryPage.test.tsx](../src/DiscoveryPage.test.tsx) exercises the
   screens with simulated HTTP responses. Start with the first test, then
   read the hospital-switch test. Its fictional departments share a name
   so the test catches accidental reuse of the previous hospital’s data.

## 3. Understand the query key

```ts
queryKey: ['doctors', hospitalId, departmentId]
```

Think of the query key as the address of one result in the cache.
Both hospitals have a General Medicine department. A cache entry named
only `['doctors']` could show results from the previous selection. Including
both IDs gives each assignment list a distinct address. The doctor ID is
used to pick one row from that list. No separate profile endpoint is needed.

## 4. Practice and review

Run these commands from the repository root.

```sh
npm --prefix frontend test -- src/DiscoveryPage.test.tsx
npm --prefix frontend test
npm --prefix frontend run lint
npm --prefix frontend run build
git diff --cached
```

- [ ] Explain the difference between the three places state lives — URL, query cache and search input.
- [ ] Try a search that matches nothing, then choose **Clear search**.
- [ ] Reload a profile and use **Back to doctors** on a narrow screen.
- [ ] Compare the two General Medicine lists with Developer A.
- [ ] Find the tests for mismatched responses, failed requests and missing profiles.
- [ ] Confirm a signed-out visit to `/patient` still opens sign-in.

## Interview explanation

“I built a searchable doctor directory with React Router and TanStack Query.
I put the hospital, department and doctor IDs in the URL so the page can
recover after refresh. I checked each selection against its parent and keyed
the cached lists by their IDs. I tested switching between hospitals that have
departments with the same name.”

## Pull request draft

**V04-B — Patient discovery pages**

Adds a public directory and connects the patient workspace to it. Visitors
can search each list, open a doctor profile and recover from missing or failed
results. Uses the three existing public catalog endpoints. Profiles show the
doctor’s display name, department, hospital and time zone. Availability and
booking remain outside Day 04.
