# Property Finder

Full-stack property search assessment: Java/Spring Boot backend, React/TypeScript/Vite frontend.

## Prerequisites

- Java 21
- Node.js 26 LTS and npm
- (Optional) Maven — the backend uses the bundled wrapper (`./mvnw`), so a global Maven install isn't required.

If you use [nvm](https://github.com/nvm-sh/nvm), run `nvm use` from the project root to pick up the Node version pinned in `.nvmrc`.

## Running locally

### Backend (http://localhost:8080)

```bash
cd backend
./mvnw spring-boot:run
```

### Frontend (http://localhost:5173)

```bash
cd frontend
npm install
npm run dev
```

The frontend dev server proxies `/api` requests to the backend, so no separate CORS configuration is needed locally.

## Testing

```bash
cd backend
./mvnw test
```
