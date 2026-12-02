package postgres

import (
	"context"
	"errors"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"salty/api/internal/app/port"
)

type CacheStore struct {
	pool *pgxpool.Pool
}

func NewCacheStore(pool *pgxpool.Pool) *CacheStore {
	return &CacheStore{pool: pool}
}

func (s *CacheStore) Get(ctx context.Context, key string) (port.CacheEntry, bool, error) {
	var entry port.CacheEntry
	err := s.pool.QueryRow(ctx,
		`SELECT payload, expires_at FROM tmdb_cache WHERE key = $1`, key,
	).Scan(&entry.Value, &entry.ExpiresAt)
	if errors.Is(err, pgx.ErrNoRows) {
		return port.CacheEntry{}, false, nil
	}
	if err != nil {
		return port.CacheEntry{}, false, err
	}
	return entry, true, nil
}

func (s *CacheStore) Set(ctx context.Context, key string, value []byte, ttl time.Duration) error {
	_, err := s.pool.Exec(ctx,
		`INSERT INTO tmdb_cache (key, payload, expires_at)
		 VALUES ($1, $2, $3)
		 ON CONFLICT (key) DO UPDATE
		 SET payload = EXCLUDED.payload, expires_at = EXCLUDED.expires_at`,
		key, value, time.Now().Add(ttl),
	)
	return err
}
