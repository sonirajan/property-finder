# Property Finder

A full-stack property search application. A user searches a collection of property
listings by price, bedrooms, city and keyword, and optionally ranks the matching
results by how closely each one fits an ideal budget and how recently it was listed.

## Features

- **Search filters:** minimum price, maximum price, minimum bedrooms, city (exact,
  case-insensitive), and a free-text keyword matched against each listing's description.
- **Active-only results:** pending and sold listings are never returned, regardless of
  which filters are supplied.
- **Relevance ranking:** an optional **Ideal Property Budget** ranks matching listings
  by budget fit and recency — it never excludes a listing, it only reorders results.
- **Shareable search URLs:** every applied search (filters and/or budget) is reflected
  in the browser's address bar, so a search can be bookmarked, copied, or shared, and
  reopening that URL reproduces the same results.
- **Browser navigation support:** refreshing the page, and using the browser's Back and
  Forward buttons, restore the corresponding search inputs and results.
- **Ranked property results:** when a budget is supplied, each result card shows its
  numeric relevance score alongside its address, price, and other details.
- **Pagination:** results are split into pages (default page size 5); Previous/Next
  navigation, the current page, and the applied page size are all reflected in the URL.
- **Consistent input validation:** invalid search parameters (negative prices, `minPrice`
  greater than `maxPrice`, a non-positive `targetBudget`, an invalid `page`/`pageSize`, or a
  non-numeric value for any of these) return a clear `400` response identifying what was wrong.

Not yet implemented: a status filter (deliberately out of scope — see `docs/spec.md` §6).

## Technology Stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.2.0, Maven (via the bundled Maven Wrapper) |
| Frontend | React 19, TypeScript, Vite |
| Node.js | 26 LTS |

Versions above are read directly from `backend/pom.xml`, `frontend/package.json`, and `.nvmrc`.

## Architecture

**Backend** (`backend/src/main/java/com/propertyfinder/backend/listing/`):

```mermaid
flowchart TD
    Client(["HTTP client"])

    Client -->|"GET /api/listings/search?..."| Controller["ListingController"]
    Controller -->|builds| Criteria["ListingSearchCriteria"]
    Controller -->|"searchPage(criteria, targetBudget, page, pageSize)"| Service["ListingService"]

    Service -->|"findAll()"| Loader["ListingDataLoader"]
    Loader -->|"reads once at startup"| Data[("listings.json")]
    Loader -->|produces| Listing["Listing"]
    Service -->|"getActiveListings → search → rank"| Listing

    Service -->|"score(listing, targetBudget)"| Scorer["RelevanceScorer"]
    Scorer -->|"LocalDate.now(clock)"| Clock[("Clock bean")]

    Service -->|wraps each match| Ranked["RankedListing"]
    Ranked -->|"@JsonUnwrapped"| Listing
    Service -->|slices one page| Paged["PagedListingResponse"]
    Paged -->|items| Ranked

    Criteria -.->|"invalid filter"| Invalid["InvalidSearchParameterException"]
    Service -.->|"targetBudget ≤ 0, page/pageSize < 1"| Invalid
    Controller -.->|"non-numeric param"| Mismatch["MethodArgumentTypeMismatchException"]
    Invalid -.->|caught by| Handler["ApiExceptionHandler"]
    Mismatch -.->|caught by| Handler
    Handler -->|"400"| ErrorBody["ApiError"]

    Controller -->|"200"| Paged
    Paged -.-> Client
    ErrorBody -.-> Client
```

Solid arrows are normal calls or composition; dashed arrows are the validation-error path. Each
class in the diagram:

- **`ListingDataLoader`** — loads the supplied `listings.json` dataset from the classpath
  once, at application startup, and keeps it in memory. Fails startup clearly if the file
  is missing or malformed rather than silently starting with no data.
- **`ListingSearchCriteria`** — an immutable record of the five eligibility filters. Its
  compact constructor normalizes a blank or whitespace-only `city`/`keyword` to "not
  supplied," and rejects a negative price/bedroom value or `minPrice > maxPrice` by throwing
  `InvalidSearchParameterException`.
- **`ListingService`** — the one place the active-only eligibility rule lives
  (`getActiveListings()`), built on by filtering (`search()`), ranking (`rank()`), and
  pagination (`searchPage()`). Each layer composes the one below it: eligibility → filters →
  ranking → pagination.
- **`RelevanceScorer`** — pure scoring math (budget fit + recency), with no knowledge of
  filtering, sorting, or HTTP. Takes an injected `Clock` so "today" is deterministic in tests.
- **`RankedListing`** — pairs a `Listing` with its (nullable) relevance score. Flattens the
  listing's own fields into the top level of the JSON response and omits the score entirely
  when it wasn't computed, so a request without a budget gets byte-for-byte the same shape
  as a request with filters only.
- **`PagedListingResponse`** — the outer envelope the endpoint returns: one page of
  `RankedListing`s plus `page`, `pageSize`, `totalItems`, and `totalPages`.
- **`ListingController`** — the single `GET /api/listings/search` endpoint. Binds query
  parameters, builds a `ListingSearchCriteria`, and delegates to `ListingService`. No
  filtering, scoring, or validation logic lives here.
- **`InvalidSearchParameterException`**, **`ApiError`**, **`ApiExceptionHandler`** — a
  dedicated unchecked exception for a deliberate validation failure (as opposed to a
  programming bug), the `{status, error, message}` body it's translated into, and the single,
  narrowly-scoped `@RestControllerAdvice` that performs that translation for every request.

**Frontend** (`frontend/src/`):

```mermaid
flowchart TD
    Main["main.tsx"] -->|renders| App["App.tsx<br/>(URL is the source of truth)"]

    App -->|"initialValues, onSubmit"| Form["SearchForm.tsx"]
    Form -->|"onSubmit(criteria)"| App

    App -->|"page, totalPages, onPageChange"| Pager["PaginationControls.tsx"]
    Pager -->|"onPageChange(page)"| App

    App <-->|"searchCriteriaFromParams / paramsFromSearchCriteria"| SC["searchCriteria.ts"]
    App <-->|"paginationStateFromParams / applyPaginationParams"| PS["paginationState.ts"]

    App -->|"pushState(locationSearch)"| Browser[("Browser URL / history")]
    Browser -.->|"popstate"| App

    App -->|"fetch('/api/listings/search?...')"| API[("Backend API")]
    API -.->|"PagedListingResponse JSON"| App
    App -.->|"typed as"| Types["types.ts<br/>(Listing, PagedListingResponse)"]

    App -->|renders| Result["Loading / error / empty / results list<br/>+ relevance score per item"]
```

Solid arrows are props/calls; dashed arrows are events or async responses. Each piece in the
diagram:

- **`searchCriteria.ts`** — the `SearchCriteria` type and the pure helpers that convert
  between it and `URLSearchParams` in both directions, including a canonical form used to
  avoid duplicate browser-history entries for an equivalent search.
- **`paginationState.ts`** — the `PaginationState` type (`page`, `pageSize`) and its matching
  pure helpers. Default values are omitted from the URL, but a non-default `pageSize` restored
  from a shared URL is preserved rather than silently dropped.
- **`types.ts`** — the `Listing` and `PagedListingResponse` TypeScript shapes that mirror the
  backend's JSON response.
- **`SearchForm.tsx`** — the controlled search form: five eligibility-filter inputs plus a
  visually separate "Relevance Preferences" section containing the optional Ideal Property
  Budget input.
- **`PaginationControls.tsx`** — Previous/Next buttons and a "Page X of Y" indicator. Disables
  Previous on page 1 and Next on the last page, and clamps a Previous click to the last valid
  page rather than overshooting when the current page is already out of range (e.g. from a
  stale shared URL).
- **`App.tsx`** — treats the browser URL as the single source of truth for the applied search
  and page. One `fetch` effect (with `AbortController` cancellation) is keyed on the current
  URL query string; mounting, submitting the form, changing page, and browser Back/Forward all
  just update that one piece of state. Renders the loading/error/empty/results states and each
  property card, including its relevance score when one is present.

The backend owns eligibility and ranking; the frontend owns presentation and URL state —
neither re-implements the other's responsibility.

## Relevance Ranking

Ranking is **not** an eligibility filter — `minPrice`/`maxPrice` decide whether a listing
qualifies; the Ideal Property Budget only decides how matching listings are ordered. A
listing is never excluded for being far from the ideal budget.

**Budget suitability (0–100):**
```
budgetScore = 100 * max(0, 1 - abs(listingPrice - targetBudget) / targetBudget)
```

**Recency (0–100):**
```
recencyScore = 100 / (1 + daysOld / 30)
```
`daysOld` is clamped to zero for a future `listedDate`, so a future-dated listing scores
the maximum recency rather than a negative age.

**Combined score:**
```
finalScore = 0.70 * budgetScore + 0.30 * recencyScore
```

**Deterministic ordering**, applied to the full matching, active-only result set:
1. `finalScore` descending
2. `listedDate` descending
3. `source` ascending
4. `id` ascending

The backend computes and sorts on the **full-precision** score; it is never rounded before
being returned. The frontend rounds to two decimal places only when displaying it
(e.g. `Relevance: 74.06 / 100`) — rounding is a presentation concern, not a ranking one.

**Without `targetBudget`:** no ranking or date-sorting is applied. The original filtered
result order is preserved exactly, and `relevanceScore` is omitted from the response —
this is also exactly what you get on the initial page load, before any budget is entered.

## API Documentation

### `GET /api/listings/search`

| Parameter | Type | Required | Meaning |
|---|---|---|---|
| `minPrice` | number | No | Inclusive lower price bound (eligibility); must not be negative |
| `maxPrice` | number | No | Inclusive upper price bound (eligibility); must not be negative or less than `minPrice` |
| `minBedrooms` | integer | No | Inclusive minimum bedroom count (eligibility); must not be negative |
| `city` | string | No | Exact, case-insensitive city match (eligibility) |
| `keyword` | string | No | Case-insensitive substring match against `description` (eligibility) |
| `targetBudget` | number | No | Ideal budget used for **ranking only** — never an eligibility filter; must be greater than zero when supplied |
| `page` | integer | No | One-based page number; default `1`; must be at least `1` |
| `pageSize` | integer | No | Results per page; default `5`; must be at least `1` |

**Without `targetBudget`** — plain filtered results in a paginated envelope, original order, no score:
```bash
curl "http://localhost:8080/api/listings/search?city=Springfield"
```
```json
{
  "items": [
    {
      "id": "A1",
      "source": "MLS_A",
      "address": "123 Main St, Apt 4B",
      "city": "Springfield",
      "state": "VA",
      "zip": "22150",
      "price": 450000,
      "bedrooms": 2,
      "bathrooms": 1.5,
      "sqft": 980,
      "latitude": 38.7893,
      "longitude": -77.1873,
      "listedDate": "2026-08-29",
      "status": "active",
      "description": "Bright top-floor condo near shops and transit. Pet friendly."
    }
  ],
  "page": 1,
  "pageSize": 5,
  "totalItems": 4,
  "totalPages": 1
}
```
(Three more Springfield listings omitted above for brevity — captured from a real locally
running instance; `totalItems`/`totalPages` reflect the full matching set.)

**With `targetBudget` and other filters combined** — ranked results, top-level score per item:
```bash
curl "http://localhost:8080/api/listings/search?minPrice=400000&maxPrice=700000&minBedrooms=3&city=Springfield&targetBudget=500000"
```
```json
{
  "items": [
    {
      "id": "A2",
      "source": "MLS_A",
      "address": "456 Oak Ave",
      "city": "Springfield",
      "state": "VA",
      "zip": "22150",
      "price": 525000,
      "bedrooms": 3,
      "bathrooms": 2.0,
      "sqft": 1450,
      "latitude": 38.7791,
      "longitude": -77.1901,
      "listedDate": "2026-09-02",
      "status": "active",
      "description": "Updated kitchen, fenced yard, close to schools.",
      "relevanceScore": 74.06302521008404
    }
  ],
  "page": 1,
  "pageSize": 5,
  "totalItems": 2,
  "totalPages": 1
}
```
(One more matching listing omitted above for brevity. Captured from a real locally running
instance; the exact score depends on the current date, since recency is part of the
formula. Note the full, unrounded precision — the frontend rounds this for display, the API
never does.)

**Validation and error responses:**
- No `targetBudget` does **not** imply a default value — ranking is simply not applied; this
  is also exactly what the initial page load (no parameters at all) returns.
- Every invalid request — a negative `minPrice`/`maxPrice`/`minBedrooms`, `minPrice` greater
  than `maxPrice`, a non-positive `targetBudget`, an invalid `page`/`pageSize`, or a
  non-numeric value for any of these — returns `400 Bad Request` with the same structured body:
  ```bash
  curl -i "http://localhost:8080/api/listings/search?minPrice=600000&maxPrice=400000"
  ```
  ```json
  {"status":400,"error":"Bad Request","message":"minPrice must be less than or equal to maxPrice"}
  ```
  Messages are field-specific and never expose a Java type name or raw exception text — for
  example, `minBedrooms=abc` returns `"minBedrooms must be a valid integer"`, not Spring's
  own internal conversion-failure message.
- A valid search that matches nothing still returns `200 OK` with an empty `items` array and
  `totalItems: 0`, `totalPages: 0` — this is not an error.
- A valid, positive `page` beyond the last available page also returns `200 OK` with an empty
  `items` array and accurate pagination metadata — also not an error.

## Setup and Running Locally

### Prerequisites

- **Java 21**, installed and available on `PATH`, with `JAVA_HOME` pointing at a JDK 21 install.
  Verify with:
  ```bash
  java -version
  ```
- **Node.js 26**, managed via [nvm](https://github.com/nvm-sh/nvm). From the project root:
  ```bash
  nvm use
  ```
  This reads the pinned version from `.nvmrc`. If Node 26 isn't installed yet, run `nvm install` first.
- Maven is **not** required globally — the backend ships with the Maven Wrapper (`./mvnw`), which
  downloads and uses the correct Maven version automatically.

### Initial setup

Install frontend dependencies once:
```bash
cd frontend
npm install
```
The backend has no separate install step — `./mvnw` resolves its own dependencies on first run.

### Running the backend

In its own terminal, from the project root:
```bash
cd backend
./mvnw spring-boot:run
```
Starts the Spring Boot application on **http://localhost:8080**.

### Running the frontend

In a **second** terminal, from the project root:
```bash
cd frontend
npm run dev
```
Starts the Vite dev server on **http://localhost:5173** — open this URL in a browser.

### The `/api` dev proxy

`frontend/vite.config.ts` proxies any request to `/api` through to `http://localhost:8080`,
so the frontend can call the backend with relative paths (e.g. `/api/listings/search`)
without any CORS configuration.

### Stopping the applications

Press `Ctrl+C` in each terminal.

## Testing

**Backend** (JUnit 5, via Maven Wrapper):
```bash
cd backend
./mvnw test
```
Covers active-listing eligibility, each search filter independently and in combination,
budget and recency scoring (with a fixed `Clock` for deterministic dates), deterministic
tie-breaking, full-precision score preservation, backward-compatible response shape when
`targetBudget` is absent, pagination (including ranking-before-pagination and exact-page-boundary
cases), and every semantic validation rule with its exact `{status, error, message}` response.

**Frontend** (production build — no automated test runner):
```bash
cd frontend
npm run build
```
The frontend is deliberately verified through its production build plus manual browser
checks rather than an automated component-test suite (e.g. Vitest/React Testing Library) —
the search, filtering, scoring, and ordering logic those tests would exercise are already
covered by the backend JUnit suite, and the frontend's remaining responsibility is thin
presentation and URL-state wiring. This may be reconsidered if frontend-only business logic
grows significantly in a later milestone.
