package postgres

import (
	"context"
	"errors"
	"os"
	"testing"

	"salty/api/internal/domain/user"
)

func TestUserStore(t *testing.T) {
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

	store := NewUserStore(pool)
	email := "store-test@example.com"
	t.Cleanup(func() {
		_, _ = pool.Exec(ctx, `DELETE FROM users WHERE email IN ($1, $2)`, email, "sso-test@example.com")
	})
	_, _ = pool.Exec(ctx, `DELETE FROM users WHERE email = $1`, email)

	created, err := store.Create(ctx, email, "hash")
	if err != nil {
		t.Fatal(err)
	}
	if created.ID == "" || created.Email != email || created.CreatedAt.IsZero() {
		t.Fatalf("unexpected user: %+v", created)
	}

	if _, err := store.Create(ctx, "STORE-TEST@example.com", "hash"); !errors.Is(err, user.ErrEmailTaken) {
		t.Errorf("err = %v, want ErrEmailTaken", err)
	}

	found, hash, err := store.FindCredentialsByEmail(ctx, "Store-Test@Example.com")
	if err != nil || found.ID != created.ID || hash != "hash" {
		t.Errorf("found = %+v, hash = %q, err = %v", found, hash, err)
	}

	if _, _, err := store.FindCredentialsByEmail(ctx, "ghost@example.com"); !errors.Is(err, user.ErrNotFound) {
		t.Errorf("err = %v, want ErrNotFound", err)
	}

	const ssoID = "7d5f9d8e-62a1-4e6c-9a35-0c2d1b7f4a10"
	first, err := store.Upsert(ctx, ssoID, "sso-test@example.com")
	if err != nil {
		t.Fatal(err)
	}
	second, err := store.Upsert(ctx, ssoID, "sso-test@example.com")
	if err != nil || second.ID != first.ID || !second.CreatedAt.Equal(first.CreatedAt) {
		t.Errorf("upsert is not idempotent: %+v then %+v (%v)", first, second, err)
	}

	_, hash, err = store.FindCredentialsByEmail(ctx, "sso-test@example.com")
	if err != nil || hash != "" {
		t.Errorf("hash = %q, err = %v, want an empty hash", hash, err)
	}

	if _, err := store.Upsert(ctx, "5f1d6a6b-8c34-4f5c-8f9e-1a2b3c4d5e6f", email); !errors.Is(err, user.ErrEmailTaken) {
		t.Errorf("err = %v, want ErrEmailTaken", err)
	}
}
