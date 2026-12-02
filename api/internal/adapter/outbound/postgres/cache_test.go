package postgres

import (
	"context"
	"os"
	"testing"
	"time"
)

func TestCacheStore(t *testing.T) {
	databaseURL := os.Getenv("SALTY_TEST_DATABASE_URL")
	if databaseURL == "" {
		t.Skip("SALTY_TEST_DATABASE_URL is not set")
	}

	ctx := context.Background()
	if err := Migrate(ctx, databaseURL); err != nil {
		t.Fatal(err)
	}

	pool, err := NewPool(ctx, databaseURL)
	if err != nil {
		t.Fatal(err)
	}
	defer pool.Close()

	store := NewCacheStore(pool)
	key := "test:" + t.Name()
	t.Cleanup(func() {
		_, _ = pool.Exec(ctx, `DELETE FROM tmdb_cache WHERE key = $1`, key)
	})

	if _, found, err := store.Get(ctx, key); err != nil || found {
		t.Fatalf("found = %v, err = %v, want a miss", found, err)
	}

	if err := store.Set(ctx, key, []byte(`{"a":1}`), time.Hour); err != nil {
		t.Fatal(err)
	}
	entry, found, err := store.Get(ctx, key)
	if err != nil || !found {
		t.Fatalf("found = %v, err = %v, want a hit", found, err)
	}
	if string(entry.Value) != `{"a": 1}` && string(entry.Value) != `{"a":1}` {
		t.Errorf("value = %s", entry.Value)
	}
	if !entry.ExpiresAt.After(time.Now()) {
		t.Errorf("expires_at = %v, want a future time", entry.ExpiresAt)
	}

	if err := store.Set(ctx, key, []byte(`{"a":2}`), -time.Minute); err != nil {
		t.Fatal(err)
	}
	entry, found, err = store.Get(ctx, key)
	if err != nil || !found {
		t.Fatalf("found = %v, err = %v, want an overwritten entry", found, err)
	}
	if entry.ExpiresAt.After(time.Now()) {
		t.Errorf("expires_at = %v, want a past time", entry.ExpiresAt)
	}
}
