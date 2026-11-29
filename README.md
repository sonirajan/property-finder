# Property Finder

Full-stack property search assessment.

- **Backend:** Java 21, Spring Boot 4.2.0, Maven (via Maven Wrapper)
- **Frontend:** React, TypeScript, Vite
- **Node.js:** 26 LTS

## Prerequisites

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
- Maven is **not** required globally — the backend ships with the Maven Wrapper (`./mvnw`), which downloads and uses the correct Maven version automatically.

## Initial setup

Install frontend dependencies once:

```bash
cd frontend
npm install
```

The backend has no separate install step — `./mvnw` resolves its own dependencies on first run.

## Running the backend

In its own terminal, from the project root:

```bash
cd backend
./mvnw spring-boot:run
```

This starts the Spring Boot application on **http://localhost:8080**. Leave this terminal running while you work.

## Running the frontend

In a **second** terminal, from the project root:

```bash
cd frontend
npm run dev
```

This starts the Vite dev server on **http://localhost:5173**. Leave this terminal running alongside the backend.

## The `/api` dev proxy

`frontend/vite.config.ts` configures Vite to proxy any request to `/api` through to `http://localhost:8080`:

```ts
server: {
  proxy: {
    '/api': 'http://localhost:8080',
  },
},
```

This lets the frontend call the backend using relative paths (e.g. `/api/listings/search`) without the backend needing CORS configuration, since from the browser's perspective every request still goes to `localhost:5173`.

## Verification

With both servers running:

- **Frontend:** open http://localhost:5173 in a browser — you should see the default Vite + React starter page.
- **Backend:** confirm it's listening with:
  ```bash
  curl -i http://localhost:8080/api/
  ```
- **Proxy:** confirm the frontend forwards to the backend by hitting the same path through both ports and comparing the responses:
  ```bash
  curl -i http://localhost:8080/api/    # direct to Spring Boot
  curl -i http://localhost:5173/api/    # through the Vite dev-server proxy
  ```

Both commands currently return an identical **HTTP 404**. This is expected at this stage: no `/api/...` endpoint has been implemented yet (that arrives in a later milestone). The point of this check isn't the 404 itself — it's that both responses match, which proves Vite is forwarding the request to the backend rather than answering it itself or failing to connect.

## Testing and build

**Backend tests** (JUnit):

```bash
cd backend
./mvnw test
```

**Frontend production build** (type-checks and bundles; no dedicated frontend test runner is used):

```bash
cd frontend
npm run build
```

## Stopping the applications

Press `Ctrl+C` in each terminal to stop the backend and frontend dev servers.

## Current implementation status

**Milestone 0 (scaffolding) is complete:**

- Backend and frontend projects are scaffolded and run independently.
- The Vite `/api` dev proxy is wired up and verified against the backend.

**Not yet implemented:**

- No listing search API endpoint.
- No listing data loading.
- No listing UI (the frontend still shows the default Vite + React starter page).

These arrive in subsequent milestones.
