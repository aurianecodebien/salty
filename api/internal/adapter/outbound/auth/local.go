package auth

import (
	"context"
	"errors"
	"fmt"
	"time"

	"github.com/golang-jwt/jwt/v5"

	"salty/api/internal/app/port"
	"salty/api/internal/domain/user"
)

const (
	LocalIssuer = "salty-local"
	Audience    = "salty-api"
)

type localClaims struct {
	Email string `json:"email"`
	jwt.RegisteredClaims
}

type LocalTokens struct {
	secret []byte
	ttl    time.Duration
	now    func() time.Time
}

func NewLocalTokens(secret string, ttl time.Duration) *LocalTokens {
	return &LocalTokens{secret: []byte(secret), ttl: ttl, now: time.Now}
}

func (t *LocalTokens) Issue(u user.User) (port.Token, error) {
	issuedAt := t.now()
	expiresAt := issuedAt.Add(t.ttl)

	claims := localClaims{
		Email: u.Email,
		RegisteredClaims: jwt.RegisteredClaims{
			Issuer:    LocalIssuer,
			Subject:   u.ID,
			Audience:  jwt.ClaimStrings{Audience},
			IssuedAt:  jwt.NewNumericDate(issuedAt),
			ExpiresAt: jwt.NewNumericDate(expiresAt),
		},
	}

	signed, err := jwt.NewWithClaims(jwt.SigningMethodHS256, claims).SignedString(t.secret)
	if err != nil {
		return port.Token{}, fmt.Errorf("sign token: %w", err)
	}
	return port.Token{Value: signed, ExpiresAt: expiresAt}, nil
}

func (t *LocalTokens) Verify(_ context.Context, raw string) (user.Identity, error) {
	var claims localClaims
	_, err := jwt.ParseWithClaims(raw, &claims,
		func(*jwt.Token) (any, error) { return t.secret, nil },
		jwt.WithValidMethods([]string{jwt.SigningMethodHS256.Alg()}),
		jwt.WithIssuer(LocalIssuer),
		jwt.WithAudience(Audience),
		jwt.WithExpirationRequired(),
		jwt.WithTimeFunc(t.now),
	)
	if err != nil {
		return user.Identity{}, errors.Join(user.ErrInvalidToken, err)
	}
	if claims.Subject == "" {
		return user.Identity{}, user.ErrInvalidToken
	}
	return user.Identity{UserID: claims.Subject, Email: claims.Email}, nil
}
