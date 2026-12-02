package auth

import (
	"context"
	"errors"
	"fmt"
	"sync"
	"time"

	"github.com/coreos/go-oidc/v3/oidc"

	"salty/api/internal/domain/user"
)

const discoveryTimeout = 5 * time.Second

type OIDCVerifier struct {
	issuerURL string
	audience  string

	mu       sync.Mutex
	verifier *oidc.IDTokenVerifier
}

func NewOIDCVerifier(issuerURL, audience string) *OIDCVerifier {
	return &OIDCVerifier{issuerURL: issuerURL, audience: audience}
}

func (v *OIDCVerifier) Verify(ctx context.Context, raw string) (user.Identity, error) {
	verifier, err := v.load(ctx)
	if err != nil {
		return user.Identity{}, err
	}

	token, err := verifier.Verify(ctx, raw)
	if err != nil {
		return user.Identity{}, errors.Join(user.ErrInvalidToken, err)
	}

	var claims struct {
		Email string `json:"email"`
	}
	if err := token.Claims(&claims); err != nil {
		return user.Identity{}, errors.Join(user.ErrInvalidToken, err)
	}
	if token.Subject == "" {
		return user.Identity{}, user.ErrInvalidToken
	}
	return user.Identity{UserID: token.Subject, Email: claims.Email}, nil
}

func (v *OIDCVerifier) load(ctx context.Context) (*oidc.IDTokenVerifier, error) {
	v.mu.Lock()
	defer v.mu.Unlock()

	if v.verifier != nil {
		return v.verifier, nil
	}

	discoveryCtx, cancel := context.WithTimeout(context.WithoutCancel(ctx), discoveryTimeout)
	defer cancel()

	provider, err := oidc.NewProvider(discoveryCtx, v.issuerURL)
	if err != nil {
		return nil, fmt.Errorf("%w: %v", user.ErrAuthUnavailable, err)
	}

	v.verifier = provider.Verifier(&oidc.Config{ClientID: v.audience})
	return v.verifier, nil
}
