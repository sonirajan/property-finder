# Property Finder - Product and Engineering Specification

**Status:** Updated draft - approved decisions incorporated  
**Project:** `property-finder`  
**Purpose:** Take-home full-stack software engineering assessment

## 1. Objective

Build a small, runnable full-stack application that lets a user search a collection of property listings, filter the results, rank matching listings by relevance using target budget and listing recency, and navigate through paginated results.

The implementation should prioritize correctness, understandable code, meaningful tests, and the ability to extend the solution during a live engineering discussion. Visual polish and infrastructure are secondary.

## 2. Scope

### In scope

- A React user interface that calls a real backend API.
- A Java REST API that reads the supplied JSON listing dataset.
- Filtering by minimum price, maximum price, minimum bedrooms, city, and a free-text keyword matched against the listing description.
- Relevance ranking using target budget and listing recency.
- Pagination.
- Deliberate input validation and useful error handling.
- Loading, no-results, and error states in the UI.
- Automated tests for the core search, ranking, validation, and pagination behavior.
- A README explaining how to run and test the application and describing the scoring approach and trade-offs.

### Out of scope for the initial implementation

- A database or persistent storage.
- User accounts, authentication, or authorization.
- Creating, editing, or deleting listings.
- External MLS integrations or live data ingestion.
- Map visualization, geocoding, or address normalization.
- Automatic deduplication of listings that may represent the same property.
- Production deployment, Docker, or cloud infrastructure.
- Advanced visual styling beyond a clear, usable interface.

Do not add out-of-scope functionality unless a later requirement justifies it.

## 3. Technology

- **Repository:** One Git repository containing both applications.
- **Backend:** Java 21, Spring Boot, Maven, and JUnit 5.
- **Frontend:** React, TypeScript, and Vite.
- **Development environment:** WebStorm with Claude Code.
- **Version control:** Git and GitHub.

### Why Vite instead of Webpack

Use Vite for the initial frontend setup. It provides a straightforward React + TypeScript starting point, an integrated development server, and a production build with relatively little configuration. That lets the project focus on the assessment's search behavior, API integration, ranking, pagination, and error handling.

Webpack is a capable and valid alternative, and the engineer has some familiarity with it. However, this assessment does not require a custom bundling pipeline, specialized loaders, advanced plugin configuration, or other Webpack-specific capabilities. Choosing Webpack would add setup and configuration work without solving a requirement that Vite cannot meet. The decision is about keeping this project small and focused, not about claiming that Webpack is inferior or unsuitable in general.

Do not switch bundlers or introduce custom build configuration unless a concrete project requirement justifies it.

Use a lightweight implementation. Avoid adding dependencies or architectural layers without a clear benefit for this assessment.

## 4. Repository layout

Proposed layout:

```text
property-finder/
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/
│       │   └── resources/
│       │       └── listings.json
│       └── test/
│           └── java/
├── frontend/
│   ├── package.json
│   └── src/
├── docs/
│   └── spec.md
├── CLAUDE.md
├── README.md
└── .gitignore
```

The supplied `sample_listings.json` will be copied into the backend resources as `listings.json`. Keep the original listing fields and values; do not silently alter the supplied records.

## 5. Listing data

Each listing contains:

- `id`: string; unique within a source, but not guaranteed to be globally unique.
- `source`: string identifying the feed, such as `MLS_A` or `MLS_B`.
- `address`: free-text street address.
- `city`, `state`, `zip`: strings.
- `price`: numeric USD list price.
- `bedrooms`: integer.
- `bathrooms`: numeric value.
- `sqft`: integer.
- `latitude`, `longitude`: numeric values.
- `listedDate`: ISO date string (`YYYY-MM-DD`).
- `status`: string such as `active`, `pending`, or `sold`.
- `description`: free text.

Treat `(source, id)` as the listing's identity. Do not use `id` alone as a globally unique key.

The sample contains records that may describe similar or duplicate properties across feeds. Preserve them as separate feed records in the initial implementation. Deduplication is not a stated requirement.

## 6. Search behavior

The initial application returns **active listings only**. Listings with `pending` or `sold` status must be excluded from search results, even when they match all user-supplied filters. Do not add a status filter to the initial search UI or API. Keep this eligibility rule in one clearly identifiable place in the backend so it can be extended if a future requirement asks users to search other statuses. Do not build that future filter now.

The search operation supports these inputs:

| Input | Meaning | Proposed behavior |
|---|---|---|
| `minPrice` | Minimum list price | Inclusive lower bound |
| `maxPrice` | Maximum list price | Inclusive upper bound |
| `minBedrooms` | Minimum bedroom count | Inclusive lower bound |
| `city` | City name | Trim surrounding whitespace and compare without case sensitivity |
| `keyword` | Free-text term | Trim surrounding whitespace and perform a case-insensitive substring match against `description` only |
| `targetBudget` | User's ideal property budget in USD | Required input for relevance ranking; it is separate from the price filters and does not exclude listings by itself |
| `page` | Requested page number | One-based page numbering; default `1` |
| `pageSize` | Number of results per page | Must be greater than zero; agreed default `5` |

The user enters `targetBudget` separately from the optional search filters. The UI should visually group it under a section such as **Relevance preferences**, rather than presenting it as another minimum/maximum price filter. It represents the buyer's ideal spending amount, not a hard affordability limit. For every ranked search, the user must provide a positive target budget.

Filters should be combinable. A listing must satisfy every supplied filter to remain in the result set. If a filter is omitted, that filter does not restrict the result set. An empty or whitespace-only city or keyword should be treated as not supplied.

Apply the active-status eligibility rule and user-supplied filters before ranking. Rank the complete matching result set before pagination. This ensures that each page is a slice of the globally ranked matching result set, rather than a separately ranked subset.

## 7. Relevance ranking

The assessment requires ranking to use both `targetBudget` and listing recency, but does not prescribe an exact formula. The formula below is the agreed initial approach for this assessment. It is a deliberate, explainable product decision, not a formula prescribed by the assessment.

### Approved scoring formula

1. **Budget score (0-100):**

   ```text
   budgetScore = max(0, 100 * (1 - abs(listing.price - targetBudget) / targetBudget))
   ```

   A listing closer to the target budget receives a higher score. The absolute difference means that prices equally far above and below the ideal budget receive the same budget score. The score is clamped to the range 0-100 and reaches zero when the absolute price difference is equal to or greater than the target budget. A zero budget score does not itself exclude the listing; eligibility is determined by the search filters.

2. **Recency score (0-100):**

   ```text
   ageInDays = max(0, daysBetween(listing.listedDate, today))
   recencyScore = 100 / (1 + ageInDays / 30)
   ```

   More recently listed properties receive a higher score. Calculate `today` using an injectable Java `Clock` so tests can use a fixed date and produce deterministic results. If a listing date is in the future, treat its age as zero days (recency score 100) rather than producing a score above 100. The formula produces a score in the range greater than 0 and at most 100; a listing 30 days old scores 50.

3. **Combined relevance score (0-100):**

   ```text
   relevanceScore = 0.70 * budgetScore + 0.30 * recencyScore
   ```

   The agreed 70/30 weights prioritize budget fit while still rewarding recency. Keep the weights in clearly named constants rather than scattering numeric values throughout the code. Keep full precision when sorting; round only the displayed score (for example, to two decimal places).

### Ordering and ties

Sort matching listings by:

1. `relevanceScore` descending.
2. `listedDate` descending.
3. `source` ascending.
4. `id` ascending.

The final fields provide deterministic ordering when scores and dates are tied.

### Agreed target-budget behavior

`targetBudget` is mandatory for every ranked search and must be greater than zero. It is entered in a separate **Relevance preferences** section of the search UI. It is not the same as `minPrice` or `maxPrice`, and it does not act as a hard price filter. It represents the buyer's ideal spending amount. It is a search-level input, not a global account-profile setting. Account profiles and saved searches are out of scope.

### Agreed scoring decisions

- Budget suitability has 70% weight; listing recency has 30% weight.
- Budget fit is based on absolute distance from the ideal budget, so equally priced deviations above and below the target receive equal budget scores.
- Budget and recency scores are each on a 0-100 scale; the combined relevance score is also on a 0-100 scale.
- A future `listedDate` is treated as today for scoring.
- Use full-precision relevance values for sorting and round only for display.

Do not change the scoring formula or weights without updating this specification and its tests.

## 8. Proposed REST API contract

### Search listings

```http
GET /api/listings/search
```

Proposed query parameters:

```text
minPrice
maxPrice
minBedrooms
city
keyword
targetBudget (optional; positive number when supplied; enables relevance ranking)
page
pageSize
```

Example:

```http
GET /api/listings/search?minPrice=300000&maxPrice=600000&minBedrooms=2&city=Springfield&keyword=condo&targetBudget=500000&page=1&pageSize=5
```

### Successful response

Proposed response shape:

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
      "listedDate": "2026-08-29",
      "status": "active",
      "description": "Bright top-floor condo near shops and transit. Pet friendly.",
      "relevanceScore": 82.45
    }
  ],
  "page": 1,
  "pageSize": 5,
  "totalItems": 1,
  "totalPages": 1
}
```

The example values illustrate the shape only; the actual score must be calculated by the implemented formula.

An empty search result should return HTTP `200 OK` with an empty `items` array, `totalItems: 0`, and `totalPages: 0`, rather than an error. A valid positive page number that is greater than `totalPages` should also return HTTP `200 OK` with an empty `items` array and the correct pagination metadata; it is not an invalid request. For example, if there are 12 matches and `pageSize=5`, a request for page 4 returns an empty `items` array, `page: 4`, `pageSize: 5`, `totalItems: 12`, and `totalPages: 3`.

### Invalid request response

Invalid parameters should return HTTP `400 Bad Request` with a clear, consistent error response. For example:

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "minPrice must be less than or equal to maxPrice"
}
```

The exact error response fields can be finalized during implementation, but messages must identify the invalid input clearly. Avoid returning stack traces to the client.

## 9. Validation rules

At minimum, validate the following deliberately:

- `minPrice` and `maxPrice`, when supplied, cannot be negative.
- `minPrice` cannot be greater than `maxPrice`.
- `minBedrooms`, when supplied, cannot be negative.
- A positive `targetBudget` is required for relevance-ranked searches. Omitting `targetBudget` is supported for backward-compatible unranked searches; in that case, results retain the existing search order and omit `relevanceScore`.
- `page` must be at least `1`.
- `pageSize` must be greater than zero.
- Invalid numeric values must produce a clear client error, not an application crash.

Pagination behavior: if `page` is a valid positive integer but is beyond the last available page, return HTTP `200 OK` with an empty `items` array and accurate pagination metadata. A search with no matches is not an error. Invalid page values (zero, negative, or non-numeric) return HTTP `400 Bad Request`.

## 10. Frontend behavior

The React UI should provide real inputs for the optional search filters:

- Minimum price.
- Maximum price.
- Minimum bedrooms.
- City.
- Description keyword.

The UI must also provide a **separate, optional target-budget input** under a clearly differentiated section such as **Relevance preferences**. Label it as the user's ideal property budget and explain that it affects ranking, not eligibility. Do not place it visually alongside min/max price as though it were another hard search filter. The field may be left blank; doing so returns unranked results in the existing search order. Entering a positive target budget activates relevance ranking. This is a per-search input; do not add account-profile or saved-search functionality.

It should also provide a search action and display ranked results for the current page. Each result must show, at minimum:

- Address.
- Price.
- Bedroom count.
- Relevance score.

The UI should include:

- Results must contain active listings only. Do not show pending or sold listings, and do not add a status filter control in the initial version.
- A visible loading state while a request is in progress.
- A useful no-results state when no listings match.
- A useful error state when the API returns an error or cannot be reached.
- Pagination controls that show the current page and allow moving between pages. Disable **Previous** on page 1. Disable **Next** when the current page is the last available page (or when there are no results), so the normal UI cannot request a page beyond the end. The backend must still handle a direct or accidental out-of-range request by returning HTTP `200 OK` with an empty `items` array and accurate pagination metadata.
- A way to submit updated search criteria.

When search criteria change and a new search is submitted, reset pagination to page `1`.

Use a Vite development proxy for `/api` requests if appropriate, so the frontend can call the backend without unnecessary CORS configuration during local development.

## 11. Testing strategy

Automated tests for core business behavior must be added alongside each backend feature as it is implemented. Do not defer the required backend test coverage to the end. Frontend behavior will be verified through production builds and manual end-to-end checks in the initial scope; dedicated component tests are deferred as described below.

### Backend tests

Cover at least:

- No user-supplied filters returns all active supplied listings; pending and sold listings are excluded.
- Active listings are included; pending and sold listings are excluded even when they match the other search filters.
- Each filter works independently.
- Multiple filters combine correctly.
- Minimum and maximum price boundaries are inclusive.
- City matching ignores case and surrounding whitespace.
- Keyword matching is case-insensitive and checks the description.
- Target-budget and recency scoring produce expected scores using a fixed `Clock`.
- Relevance ordering is descending.
- Tied scores use the documented deterministic tie-breakers.
- No matching listings returns an empty result.
- `minPrice > maxPrice` is rejected.
- Negative price or bedroom values are rejected.
- Invalid target budget, page, and page size are rejected.
- First page and final page behave as specified.
- A valid page beyond the final page returns HTTP `200 OK` with an empty `items` array and correct metadata.

### Frontend verification and deferred component tests

Do not introduce a dedicated frontend component-testing framework (such as Vitest with React Testing Library) in the initial implementation. The assessment explicitly requires an automated test suite for core logic and edge cases; the search, filtering, scoring, validation, and pagination business rules will be covered primarily by the backend JUnit suite. Given the limited scope and time, a separate React component-testing setup is not an initial priority.

This does not mean the frontend can go unverified. For each relevant milestone:

- Run the frontend production build (for example, `npm run build`) and fix build or type-checking errors.
- Manually verify the end-to-end UI flows in the browser, including search submission, displayed results, loading, no-results, error, and pagination behavior as those features are implemented.
- Verify that the UI calls the real backend API rather than relying on hard-coded sample results.

Reconsider automated component tests if the UI becomes substantially more complex, if a later requirement makes component behavior difficult to verify manually, or if time remains after the required backend tests and end-to-end behavior are complete. Do not add frontend testing dependencies preemptively.

## 12. Incremental implementation and commit strategy

**Critical working rule: do not ask the AI agent to implement the entire specification in one task.** Implement one milestone at a time. Each milestone should result in a small, reviewable change, passing relevant tests, and a separate Git commit.

The following order delivers a working end-to-end application early and adds requirements progressively.

### Milestone 0 - Repository and application skeleton

- Create the backend Spring Boot Maven project.
- Create the frontend React + TypeScript Vite project.
- Confirm both applications start locally.
- Add the basic README and `.gitignore`.

Suggested commit:

```text
chore: scaffold backend and frontend applications
```

### Milestone 1 - First end-to-end vertical slice

- Load the supplied JSON dataset in the backend.
- Add a simple endpoint that returns the listings without filters or ranking.
- Build a basic React page that calls the endpoint and displays address, price, and bedrooms.
- Add tests for JSON loading and the basic endpoint.

Suggested commit:

```text
feat: load listings and display them in the UI
```

### Milestone 2 - Search filters

- Add backend filtering for minimum price, maximum price, minimum bedrooms, city, and description keyword.
- Add focused backend tests for each filter and combinations.
- Add the corresponding React inputs and connect them to the API.
- Reset the page to `1` when a new search is submitted.

Suggested commit:

```text
feat: add listing search filters
```

### Milestone 3 - Relevance ranking

- Implement the approved budget and recency scores and the combined relevance score exactly as documented in Section 7.
- Implement deterministic tie-breaking.
- Add scoring and ordering tests using a fixed `Clock`.
- Add the optional target-budget input in a separate **Relevance preferences** section and display relevance scores in the UI.

Suggested commit:

```text
feat: rank listings by budget and recency
```

### Milestone 4 - Pagination

- Add backend pagination after filtering and ranking.
- Return pagination metadata.
- Add tests for first page, final page, page beyond the end, and invalid page size.
- Add frontend pagination controls; verify Previous and Next are disabled at their respective boundaries.

Suggested commit:

```text
feat: paginate ranked listing results
```

### Milestone 5 - Validation, final verification, and delivery

Combines what were originally two separate milestones (validation/UI states, and final
verification/delivery) into one final delivery milestone, to reduce implementation overhead
given the project's time constraint. Every requirement originally assigned to either is kept
below unchanged — combining them changes delivery sequencing only, not scope.

- Complete deliberate backend validation and consistent error responses.
- Add tests for invalid filters and pagination inputs.
- Implement loading, no-results, and error UI states.
- Verify that failed requests do not leave the UI in a misleading state.
- Run the complete backend JUnit test suite.
- Run the frontend production build and manually verify the end-to-end user flow; a dedicated frontend component-test suite is deferred in the initial scope.
- Finalize the README, including setup commands, run commands, test commands, API example, scoring formula, and trade-offs.
- Confirm a clean Git working tree and create the requested project ZIP when the recruiter specifies the submission process.

Suggested commits:

```text
feat: handle invalid searches and UI request states
```
```text
docs: document setup, API, and ranking approach
```

### Definition of done for every milestone

Before committing a milestone:

1. The change satisfies only the milestone's stated scope.
2. Relevant tests have been added or updated and pass.
3. The application still runs.
4. The code diff has been reviewed in WebStorm.
5. No unrelated formatting, refactoring, dependencies, or generated files have slipped into the change.
6. The engineer can explain the changed code and its trade-offs.
7. The milestone is committed separately.

Do not combine all milestones into one final commit. Keep commits small and meaningful. If a milestone proves too large, split it into smaller commits.

## 13. Working agreement for Claude Code

When using Claude Code on this project:

- Read this specification and `CLAUDE.md` before starting a task.
- Work on only the milestone explicitly requested by the engineer.
- Before editing, summarize the intended changes and identify the files likely to change.
- Do not implement future milestones preemptively.
- Do not modify unrelated files or perform broad refactoring without approval.
- Ask before adding a dependency or introducing a new architectural layer.
- Add or update backend automated tests in the same milestone as the business behavior they verify. For the frontend, run build checks and manually verify the relevant user flows; do not add component-testing dependencies unless explicitly approved.
- Run the relevant tests and report the exact commands and outcomes.
- Summarize changed files, design decisions, assumptions, and any remaining issues.
- Do not create Git commits unless the engineer explicitly asks. The engineer reviews and commits each milestone.

## 14. Approved decisions summary

The following decisions are approved for the initial implementation:

- Return active listings only. Exclude pending and sold listings. Do not expose a status filter in the initial UI or search API. Keep the status eligibility rule centralized so a future status-filter requirement can be added without scattering status checks throughout the code.
- Disable the Previous button on page 1 and the Next button on the last page (and when there are no results).
- A valid positive page number beyond the last page returns HTTP `200 OK` with an empty `items` array and accurate pagination metadata. Invalid page values still return HTTP `400 Bad Request`.
- Rank the complete filtered, active-only result set before slicing it into pages.
- Resolve relevance-score ties by `listedDate` descending, then `source` ascending, then `id` ascending.

**Other agreed decisions:**

- Use Vite rather than Webpack for the initial React + TypeScript setup because it meets the assessment's needs with less configuration. Webpack remains a valid alternative, but no current requirement justifies its additional setup.
- Defer a dedicated React component-testing framework in the initial scope. Prioritize the required backend JUnit tests, while still running frontend production builds and manually verifying UI/API integration and user flows. Reconsider component tests if later complexity or requirements justify them.
- `targetBudget` is required for ranked searches, entered separately from the optional price filters under **Relevance preferences**, and used for ranking rather than as a hard price filter. It is a per-search preference, not an account-profile setting.
- Relevance scoring uses 70% budget suitability and 30% listing recency, with the formula and edge-case behavior documented in Section 7.
- The default `pageSize` is `5`; clients may request another positive page size.

Update this specification whenever an agreed decision changes.
