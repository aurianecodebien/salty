package port

import (
	"context"
	"time"

	"salty/api/internal/domain/user"
)

type UserRepository interface {
	Create(ctx context.Context, email, passwordHash string) (user.User, error)
	FindCredentialsByEmail(ctx context.Context, email string) (user.User, string, error)
	Upsert(ctx context.Context, id, email string) (user.User, error)
}

type PasswordHasher interface {
	Hash(password string) (string, error)
	Compare(hash, password string) error
}

type Token struct {
	Value     string
	ExpiresAt time.Time
}

type TokenIssuer interface {
	Issue(u user.User) (Token, error)
}

type TokenVerifier interface {
	Verify(ctx context.Context, raw string) (user.Identity, error)
}
