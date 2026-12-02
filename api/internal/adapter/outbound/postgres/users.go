package postgres

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
	"github.com/jackc/pgx/v5/pgxpool"

	"salty/api/internal/domain/user"
)

const uniqueViolation = "23505"

type UserStore struct {
	pool *pgxpool.Pool
}

func NewUserStore(pool *pgxpool.Pool) *UserStore {
	return &UserStore{pool: pool}
}

func (s *UserStore) Create(ctx context.Context, email, passwordHash string) (user.User, error) {
	var created user.User
	err := s.pool.QueryRow(ctx,
		`INSERT INTO users (email, password_hash) VALUES ($1, $2)
		 RETURNING id::text, email, created_at`,
		email, passwordHash,
	).Scan(&created.ID, &created.Email, &created.CreatedAt)
	if isUniqueViolation(err) {
		return user.User{}, user.ErrEmailTaken
	}
	if err != nil {
		return user.User{}, err
	}
	return created, nil
}

func (s *UserStore) FindCredentialsByEmail(ctx context.Context, email string) (user.User, string, error) {
	var (
		found user.User
		hash  *string
	)
	err := s.pool.QueryRow(ctx,
		`SELECT id::text, email, password_hash, created_at FROM users WHERE lower(email) = lower($1)`,
		email,
	).Scan(&found.ID, &found.Email, &hash, &found.CreatedAt)
	if errors.Is(err, pgx.ErrNoRows) {
		return user.User{}, "", user.ErrNotFound
	}
	if err != nil {
		return user.User{}, "", err
	}
	if hash == nil {
		return found, "", nil
	}
	return found, *hash, nil
}

func (s *UserStore) Upsert(ctx context.Context, id, email string) (user.User, error) {
	var stored user.User
	err := s.pool.QueryRow(ctx,
		`INSERT INTO users (id, email) VALUES ($1::uuid, $2)
		 ON CONFLICT (id) DO UPDATE SET email = EXCLUDED.email
		 RETURNING id::text, email, created_at`,
		id, email,
	).Scan(&stored.ID, &stored.Email, &stored.CreatedAt)
	if isUniqueViolation(err) {
		return user.User{}, user.ErrEmailTaken
	}
	if err != nil {
		return user.User{}, err
	}
	return stored, nil
}

func isUniqueViolation(err error) bool {
	var pgErr *pgconn.PgError
	return errors.As(err, &pgErr) && pgErr.Code == uniqueViolation
}
