# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project state

This repository is a full-stack property search application. **All milestones (0 through the combined final Milestone 5) are implemented and tested**: scaffolding, the unfiltered listing endpoint, the five search filters with shareable URL state, budget/recency relevance ranking, pagination, and consistent semantic validation with structured `{status, error, message}` error responses. The full specification lives in `docs/spec.md` — read it before doing any work here; it is the source of truth and takes precedence over any summary below.

## Working agreement (from docs/spec.md §13)

- Work on only the milestone explicitly requested by the engineer — do not implement future milestones preemptively (see Milestones below).
- Before editing, summarize the intended changes and identify the files likely to change.
- Do not modify unrelated files or perform broad refactoring without approval.
- Ask before adding a dependency or introducing a new architectural layer.
- Add or update backend automated tests in the same milestone as the behavior they verify — do not defer backend test coverage to the end. For the frontend, run build checks and manually verify the relevant user flows; do not add component-testing dependencies (e.g. Vitest, React Testing Library) unless explicitly approved.
- Run the relevant tests and report the exact commands and outcomes.
- Summarize changed files, design decisions, assumptions, and remaining issues when a milestone is done.
- **Do not create Git commits unless the engineer explicitly asks.** The engineer reviews and commits each milestone separately.

## Technology and layout

- **Backend:** Java 21, Spring Boot 4.2.0, Maven Wrapper, JUnit 5, under `backend/` (`pom.xml`, `src/main/java`, `src/main/resources/listings.json`, `src/test/java`).
- **Frontend:** React 19, TypeScript, Vite, under `frontend/` (`package.json`, `src/`). A Vite dev proxy forwards `/api` to the backend so the frontend can call it locally without CORS configuration.
- Avoid adding dependencies or architectural layers beyond what's needed for this project.

Confirmed actual commands: `./mvnw test` and `./mvnw spring-boot:run` (from `backend/`) — use the Maven Wrapper, not a global `mvn`, as the standard command. `npm install`, `npm run dev`, and `npm run build` (from `frontend/`). Do not add a frontend test runner (`npm test`, Vitest, etc.) — see Testing strategy below.

## Domain model and core rules

Listing identity is `(source, id)` together, **not** `id` alone — the sample data can contain the same `id` across different `source` feeds (e.g. `MLS_A`, `MLS_B`), and duplicates across feeds are preserved, not deduplicated.

**Active-only eligibility** is a hard rule applied before anything else: only `status == active` listings are ever returned. `pending`/`sold` listings are excluded even when they match every filter. This check must live in exactly one clearly identifiable place in the backend (not scattered) so a future status filter could extend it later — but do not build that filter now.

**Pipeline order matters:** eligibility filter → user filters → rank the *entire* matching set → paginate. Each page must be a slice of the fully ranked result set, never a page-then-rank operation.

### Filters (all combinable; omitted filter = no restriction)
`minPrice`/`maxPrice` (inclusive bounds), `minBedrooms` (inclusive), `city` (trim + case-insensitive exact match), `keyword` (trim + case-insensitive substring match against `description` only). Blank/whitespace-only `city`/`keyword` count as not supplied.

### Relevance ranking (docs/spec.md §7) — do not change without updating the spec
`targetBudget` is required and > 0 for every ranked search; it affects ranking only, never eligibility, and is distinct from `minPrice`/`maxPrice`.

```
budgetScore   = max(0, 100 * (1 - abs(listing.price - targetBudget) / targetBudget))
ageInDays     = max(0, daysBetween(listing.listedDate, today))   // future dates -> age 0
recencyScore  = 100 / (1 + ageInDays / 30)
relevanceScore = 0.70 * budgetScore + 0.30 * recencyScore
```

- Inject `today` via a Java `Clock` so tests are deterministic.
- Keep the 0.70/0.30 weights as named constants, not inline literals.
- Sort full precision; round only for display (2 decimals).
- Sort/tie-break order: `relevanceScore` desc → `listedDate` desc → `source` asc → `id` asc.

### Pagination
One-based `page` (default 1), `pageSize` > 0 (default 5). A valid page beyond the last page returns `200 OK` with empty `items` and correct `totalItems`/`totalPages` — this is not an error. Invalid `page`/`pageSize` (zero, negative, non-numeric) returns `400 Bad Request`. Submitting a new search from the UI always resets to page 1.

### API contract (docs/spec.md §8)
`GET /api/listings/search` with query params `minPrice, maxPrice, minBedrooms, city, keyword, targetBudget (optional — enables ranking when supplied), page, pageSize`. Success: `200` with `{ items[], page, pageSize, totalItems, totalPages }`. Validation failure: `400` with `{ status, error, message }` — never leak stack traces.

### Frontend UX rules
The optional `targetBudget` input must live in a visually separate **Relevance preferences** section, never alongside the optional min/max price filters — it's framed as "ideal budget for ranking," not a hard limit. Leaving it blank is a normal, supported search; entering it activates ranking. Must handle loading, no-results, and error states explicitly. Pagination controls disable Previous on page 1 and Next on the last page (or on no results).

## Testing strategy (docs/spec.md §11)

Required automated coverage is **backend JUnit tests only** — core search, filtering, scoring, validation, and pagination logic must be tested there as each feature is built.

Frontend is deliberately verified without a component-testing framework: run `npm run build` (fix any build/type errors) and manually check the relevant flows in the browser (search submission, results, loading, no-results, error, pagination) as each feature lands, including confirming the UI calls the real backend API rather than hard-coded data. Do **not** add Vitest, React Testing Library, or any other frontend test runner preemptively — only reconsider this if UI complexity grows, a requirement makes manual verification impractical, or time remains after required backend tests and end-to-end checks are done.

## Milestones (docs/spec.md §12)

Implement and commit one at a time, in order; each is a separate, reviewable, tested change:

0. ✅ Scaffold backend (Spring Boot/Maven) and frontend (React/TS/Vite); confirm both run.
1. ✅ Load `listings.json`; unranked, unfiltered listing endpoint + basic UI list.
2. ✅ Search filters (backend + UI), shareable/canonical search URL state.
3. ✅ Relevance ranking (budget + recency, tie-breaking, fixed-`Clock` tests, Relevance preferences UI section, full-precision scoring).
4. ✅ Pagination (backend metadata + tests, frontend Previous/Next controls) — one end-to-end increment covering both backend and frontend.
5. ✅ Validation, consistent `{status, error, message}` error responses (via a narrowly-scoped `@RestControllerAdvice`), loading/no-results/error UI states, final JUnit suite run, frontend production build + manual end-to-end verification, and README finalization — Milestones 5 and 6 combined into one final delivery milestone (see `docs/spec.md` §12).

Definition of done per milestone: scope matches only that milestone, tests added/passing, app still runs, no unrelated changes slipped in, and the engineer can explain the diff and its trade-offs.
