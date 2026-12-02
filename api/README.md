# Salty API

Go, hexagonal architecture. Module `salty/api`.

## Structure

```text
cmd/
  api/        HTTP server entry point, wiring only
  migrate/    applies database migrations
internal/
  domain/     entities and business rules, no external dependency
  app/        use cases and ports
    port/     interfaces implemented by outbound adapters
  adapter/
    inbound/http/       router, handlers, middlewares
    outbound/postgres/  pool, migrations (embedded SQL)
  platform/
    config/   environment configuration
    logger/   slog setup
```

## Rules

- Dependencies point inward: `adapter -> app -> domain`.
- `domain` imports nothing outside the standard library.
- `app` defines the ports, adapters implement them.
- Inbound adapters call use cases, never an outbound adapter directly.
- `cmd/api` is the only place where adapters and use cases are assembled.

## Configuration

See `.env.example`: `API_PORT`, `DATABASE_URL`, `LOG_LEVEL`.

## Run

```bash
export $(cat .env.example | xargs)
go run ./cmd/migrate
go run ./cmd/api
```

- `GET /health`: process is up
- `GET /ready`: database answers

## Migrations

SQL files live in `internal/adapter/outbound/postgres/migrations` and are applied with `go run ./cmd/migrate` (goose).

## Test

```bash
go vet ./... && go test ./...
```
