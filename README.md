# salty

## Local backend stack

`docker compose up -d --build` starts PostgreSQL (`:5432`), MinIO (`:9000`, console `:9001`, bucket `salty` created automatically) and the API (http://localhost:8080/health).
Defaults work out of the box; copy `.env.example` to `.env` to override them. `docker compose down -v` resets the data.

## Projects

- `api/` — Go (`cd api && go run .`, http://localhost:8080/health)
- `web/` — React + TypeScript + Vite (`cd web && npm install && npm run dev`)
- `mobile/` — Kotlin + Jetpack Compose / Material 3 (`cd mobile && ./gradlew :app:assembleDebug`)
