# Day 1 — understand your frontend scaffold

Task: `V01-B`. Owner: Developer B. Work through the files below in order.
The goal is to explain how one URL becomes a screen and how a test verifies it.

## 1. Separate the tools' jobs

| Tool | Its job in this project |
| --- | --- |
| React | Describe the interface as reusable components. |
| React DOM | Render those components into the browser document. |
| TypeScript | Check types during development and builds; browsers run the compiled JavaScript. |
| Vite | Run the local development server and build production assets. |
| React Router | Select a page from the URL and navigate between pages. |
| Tailwind CSS | Generate CSS utilities used in JSX, such as `flex` and `py-6`. |
| Oxlint | Find code issues; this comes from the official Vite template. |
| Vitest | Discover and execute automated tests. |
| React Testing Library | Render components and find elements as users encounter them. |
| user-event | Simulate interactions, including clicking navigation links. |
| jsdom | Provide a browser-like document for component tests. |

Application dependencies live in `dependencies`; development/build/test tools
live in `devDependencies`. The lockfile records the exact installed tree.

## 2. Trace the startup

```text
index.html: <div id="root">
    ↓ loads /src/main.tsx
main.tsx: createRoot(rootElement).render(...)
    ↓ supplies BrowserRouter and StrictMode
App.tsx: Routes matches the current URL
    ↓ selects a child route under RootLayout
RootLayout.tsx: header + main containing Outlet + footer
    ↓ Outlet renders the selected page
WelcomePage / WorkspacePage / NotFoundPage
```

Read `index.html` and `src/main.tsx` side by side. The root element is where
React mounts the application. The explicit missing-root check avoids pretending
the element always exists.

`StrictMode` enables extra development checks; it is different from TypeScript's
`strict` compiler option. `BrowserRouter` makes browser URLs available to React
Router. Keeping it outside `App` also lets tests supply their own router.

## 3. Understand components and props

Open `src/pages/WorkspacePage.tsx`. A component is a function that returns JSX,
the markup-like syntax in a `.tsx` file. JSX becomes JavaScript during the build.

The `workspace` prop is input supplied by a parent component. One WorkspacePage
renders all four placeholders because the label comes from that input. This
avoids copying four nearly identical page files.

Open `src/workspaces.ts`. The `Workspace` interface describes the shape of the
data. The path union allows only the four declared paths. `satisfies` verifies
that each entry fits that shape while preserving useful inferred types.
These descriptions are local navigation data, not backend contracts.

In `App.tsx`, `.map()` turns each workspace into a route. The stable `key`
helps React identify entries in the list. The `index` route means the welcome
page at the parent URL; `*` handles unmatched paths.

## 4. Understand the shared layout

Read `src/components/RootLayout.tsx`:

- `Link` navigates within the application without a full document reload.
- `NavLink` also tells us whether its destination is active and provides
  `aria-current="page"` for the active link.
- `Outlet` is the position where a matched child page is rendered.
- `<header>`, `<nav>`, `<main>`, and `<footer>` describe the document's structure.
- The skip link gives keyboard users a shortcut to the main content.
- These visible navigation links grant no permissions. Authorization belongs
  to a later day's work and will also require backend enforcement.

Click Doctor, then Reception. The main page changes while both use the same
header and footer. Refresh `/doctor` to see that the URL still selects that page.

## 5. Understand styles and configuration

`src/index.css` imports Tailwind and defines the shared colors. Classes such as
`flex` and `gap-1` are Tailwind utilities. Classes such as `workspace-link` are
custom CSS for repeated visual patterns. Media queries stack the layout on
smaller screens; reduced-motion preferences disable the hover transition.

`vite.config.ts` registers the React and Tailwind plugins.
`vitest.config.ts` configures React tests, jsdom, cleanup helpers, and mock resets.
Keeping test configuration separate avoids loading CSS tooling for DOM tests.

`tsconfig.app.json` enables strict checking and checks application/test files.
`noUncheckedIndexedAccess` makes possibly missing indexed values explicit.
`tsconfig.node.json` checks the tool configuration files.

`package.json` scripts are named commands. `npm run build` checks TypeScript
before Vite bundles the application. Generated `dist/` and `node_modules/`
directories are ignored by Git. Environment files are also ignored.

## 6. Read a test as a user story

Open `src/App.test.tsx` and read the Patient navigation test:

1. Render App inside MemoryRouter at `/`.
2. Find the Patient link inside Main navigation.
3. Verify its destination, then click it.
4. Find the Patient workspace heading.
5. Verify the active-link marker and shared layout remain present.

MemoryRouter holds a URL history in memory for tests. jsdom supplies a document,
but it does not verify visual layout like a real browser does.
`getByRole` checks accessible roles and names, which is more useful than testing
an implementation's private variables. jest-dom adds assertions such as
`toBeInTheDocument` and `toHaveAttribute`.

The suite contains seven checks: welcome, four workspaces, unknown-page recovery,
and no backend requests during navigation. Test cleanup prevents one test's
document or mocks from affecting another.

The tests initially failed against the Vite starter. After implementation,
they also caught missing whitespace around the welcome heading's line break.
The markup was corrected and all seven passed.

## Small learning exercises

Do these locally when you are ready, and restore the original text afterward:

1. Change the welcome paragraph, save, and observe Vite update the page.
2. Change the welcome heading, run `npm test`, and explain why its test fails.
3. Temporarily mistype one workspace path as `/doctro`, run
   `npm run typecheck`, and explain the type error.
4. Trace `/doctor` from the workspace entry to Route to Outlet to WorkspacePage.

These exercises do not require adding features. Ask for explanations file by
file; the chat will ask learning questions one at a time. Day 2 requires your
explicit permission after the prerequisite work and co-developer review.

## Official references

- [React: describing the UI](https://react.dev/learn/describing-the-ui)
- [TypeScript: everyday types](https://www.typescriptlang.org/docs/handbook/2/everyday-types.html)
- [Vite: getting started](https://vite.dev/guide/)
- [React Router: declarative installation](https://reactrouter.com/start/declarative/installation)
- [Tailwind: Vite installation](https://tailwindcss.com/docs/installation/using-vite)
- [Vitest: getting started](https://vitest.dev/guide/)
- [Testing Library: React introduction](https://testing-library.com/docs/react-testing-library/intro/)
