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
    inbound/http/       router, handlers, middlewares, catalogue endpoints
    outbound/postgres/  pool, migrations (embedded SQL), TMDB cache
    outbound/tmdb/      TMDB client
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

See `.env.example`:

- `API_PORT`, `DATABASE_URL`, `LOG_LEVEL`
- `TMDB_API_TOKEN` (required): TMDB API Read Access Token, used as a Bearer token and never exposed to clients
- `TMDB_BASE_URL`, `TMDB_IMAGE_BASE_URL`: optional, default to the public TMDB endpoints

## Run

```bash
export $(cat .env.example | xargs)
go run ./cmd/migrate
go run ./cmd/api
```

- `GET /health`: process is up
- `GET /ready`: database answers

## Catalogue

Proxy of the TMDB catalogue with a PostgreSQL cache. Routes are public for now. All of them accept `language` (default `fr-FR`).

| Route | Parameters |
|---|---|
| `GET /v1/movies/trending` | `window` (`day`, `week`), `page` |
| `GET /v1/movies/popular` | `page` |
| `GET /v1/movies` | `query`, `genre`, `year`, `min_rating`, `page` |
| `GET /v1/movies/{id}` | |
| `GET /v1/genres` | |

Lists return:

```json
{
  "page": 1,
  "total_pages": 500,
  "total_results": 10000,
  "results": [
    {
      "id": 348,
      "title": "Alien",
      "overview": "...",
      "release_date": "1979-05-25",
      "poster_url": "https://image.tmdb.org/t/p/w500/....jpg",
      "backdrop_url": "https://image.tmdb.org/t/p/w780/....jpg",
      "vote_average": 8.1,
      "vote_count": 15000,
      "genre_ids": [27, 878]
    }
  ]
}
```

`GET /v1/movies/{id}` returns the same fields plus `genres` (`id`, `name`), `runtime`, `tagline`, `cast` (up to 10 entries with `name`, `character`, `profile_url`) and `trailer_key` (YouTube video key). `poster_url`, `backdrop_url`, `profile_url` and `trailer_key` are omitted when unavailable.

`GET /v1/genres` returns `{"genres": [{"id": 28, "name": "Action"}]}`.

Errors are `{"error": "..."}` with `400` (invalid parameter), `404` (unknown movie), `502` (TMDB failure) or `503` (TMDB rate limit).

`GET /v1/movies` uses TMDB search when `query` is set (genre and rating are then filtered on the returned page) and TMDB discover otherwise.

### Cache

Responses are stored in the `tmdb_cache` table. TTLs: trending and popular 1 hour, search 15 minutes, details 24 hours, genres 7 days. When TMDB fails, an expired entry is served instead of an error, except for unknown movies. A cache failure never fails a request. Responses carry a `Cache-Control` header.

## Migrations

SQL files live in `internal/adapter/outbound/postgres/migrations` and are applied with `go run ./cmd/migrate` (goose).

## Test

```bash
go vet ./... && go test ./...
```

The PostgreSQL cache test is skipped unless `SALTY_TEST_DATABASE_URL` is set.
