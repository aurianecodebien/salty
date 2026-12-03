package auth

import (
	"context"
	"crypto/rand"
	"crypto/rsa"
	"encoding/base64"
	"encoding/json"
	"errors"
	"math/big"
	"net/http"
	"net/http/httptest"
	"testing"
	"time"

	"github.com/golang-jwt/jwt/v5"

	"salty/api/internal/domain/user"
)

func TestBcryptHasher(t *testing.T) {
	hasher := NewBcryptHasher(4)

	hash, err := hasher.Hash("correct-horse")
	if err != nil {
		t.Fatal(err)
	}
	if hash == "correct-horse" {
		t.Fatal("password stored in clear")
	}
	if err := hasher.Compare(hash, "correct-horse"); err != nil {
		t.Errorf("valid password rejected: %v", err)
	}
	if err := hasher.Compare(hash, "wrong"); err == nil {
		t.Error("wrong password accepted")
	}
}

func TestLocalTokensRoundTrip(t *testing.T) {
	tokens := NewLocalTokens("0123456789abcdef0123456789abcdef", time.Hour)

	issued, err := tokens.Issue(user.User{ID: "u-1", Email: "a@b.co"})
	if err != nil {
		t.Fatal(err)
	}
	if time.Until(issued.ExpiresAt) < 59*time.Minute {
		t.Errorf("expires_at = %v", issued.ExpiresAt)
	}

	identity, err := tokens.Verify(context.Background(), issued.Value)
	if err != nil {
		t.Fatal(err)
	}
	if identity.UserID != "u-1" || identity.Email != "a@b.co" {
		t.Errorf("identity = %+v", identity)
	}
}

func TestLocalTokensRejectInvalid(t *testing.T) {
	secret := "0123456789abcdef0123456789abcdef"
	tokens := NewLocalTokens(secret, time.Hour)
	valid, _ := tokens.Issue(user.User{ID: "u-1", Email: "a@b.co"})

	expired := NewLocalTokens(secret, time.Hour)
	expired.now = func() time.Time { return time.Now().Add(-2 * time.Hour) }
	expiredToken, _ := expired.Issue(user.User{ID: "u-1", Email: "a@b.co"})

	otherSecret, _ := NewLocalTokens("another-secret-another-secret-00", time.Hour).Issue(user.User{ID: "u-1"})

	wrongAudience, _ := jwt.NewWithClaims(jwt.SigningMethodHS256, jwt.RegisteredClaims{
		Issuer:    LocalIssuer,
		Subject:   "u-1",
		Audience:  jwt.ClaimStrings{"someone-else"},
		ExpiresAt: jwt.NewNumericDate(time.Now().Add(time.Hour)),
	}).SignedString([]byte(secret))

	noneAlg, _ := jwt.NewWithClaims(jwt.SigningMethodNone, jwt.RegisteredClaims{
		Issuer:    LocalIssuer,
		Subject:   "u-1",
		Audience:  jwt.ClaimStrings{Audience},
		ExpiresAt: jwt.NewNumericDate(time.Now().Add(time.Hour)),
	}).SignedString(jwt.UnsafeAllowNoneSignatureType)

	cases := map[string]string{
		"garbage":         "not-a-token",
		"expired":         expiredToken.Value,
		"other secret":    otherSecret.Value,
		"wrong audience":  wrongAudience,
		"none algorithm":  noneAlg,
		"tampered":        valid.Value + "x",
		"empty":           "",
		"missing subject": mustSign(t, secret, jwt.RegisteredClaims{Issuer: LocalIssuer, Audience: jwt.ClaimStrings{Audience}, ExpiresAt: jwt.NewNumericDate(time.Now().Add(time.Hour))}),
	}
	for name, raw := range cases {
		t.Run(name, func(t *testing.T) {
			if _, err := tokens.Verify(context.Background(), raw); !errors.Is(err, user.ErrInvalidToken) {
				t.Fatalf("err = %v, want ErrInvalidToken", err)
			}
		})
	}
}

func mustSign(t *testing.T, secret string, claims jwt.RegisteredClaims) string {
	t.Helper()
	signed, err := jwt.NewWithClaims(jwt.SigningMethodHS256, claims).SignedString([]byte(secret))
	if err != nil {
		t.Fatal(err)
	}
	return signed
}

type fakeProvider struct {
	server *httptest.Server
	key    *rsa.PrivateKey
}

func newFakeProvider(t *testing.T) *fakeProvider {
	t.Helper()

	key, err := rsa.GenerateKey(rand.Reader, 2048)
	if err != nil {
		t.Fatal(err)
	}

	provider := &fakeProvider{key: key}
	mux := http.NewServeMux()
	mux.HandleFunc("/.well-known/openid-configuration", func(w http.ResponseWriter, r *http.Request) {
		_ = json.NewEncoder(w).Encode(map[string]any{
			"issuer":                                provider.server.URL,
			"jwks_uri":                              provider.server.URL + "/jwks",
			"authorization_endpoint":                provider.server.URL + "/auth",
			"token_endpoint":                        provider.server.URL + "/token",
			"id_token_signing_alg_values_supported": []string{"RS256"},
		})
	})
	mux.HandleFunc("/jwks", func(w http.ResponseWriter, r *http.Request) {
		_ = json.NewEncoder(w).Encode(map[string]any{
			"keys": []map[string]string{{
				"kty": "RSA",
				"use": "sig",
				"alg": "RS256",
				"kid": "test-key",
				"n":   base64.RawURLEncoding.EncodeToString(key.N.Bytes()),
				"e":   base64.RawURLEncoding.EncodeToString(big.NewInt(int64(key.E)).Bytes()),
			}},
		})
	})

	provider.server = httptest.NewServer(mux)
	t.Cleanup(provider.server.Close)
	return provider
}

func (p *fakeProvider) sign(t *testing.T, audience string, expiresAt time.Time, key *rsa.PrivateKey) string {
	t.Helper()

	token := jwt.NewWithClaims(jwt.SigningMethodRS256, jwt.MapClaims{
		"iss":   p.server.URL,
		"sub":   "kc-user-1",
		"aud":   audience,
		"email": "lea@mail.fr",
		"iat":   time.Now().Unix(),
		"exp":   expiresAt.Unix(),
	})
	token.Header["kid"] = "test-key"

	signed, err := token.SignedString(key)
	if err != nil {
		t.Fatal(err)
	}
	return signed
}

func TestOIDCVerifier(t *testing.T) {
	provider := newFakeProvider(t)
	verifier := NewOIDCVerifier(provider.server.URL, Audience)

	identity, err := verifier.Verify(context.Background(), provider.sign(t, Audience, time.Now().Add(time.Hour), provider.key))
	if err != nil {
		t.Fatal(err)
	}
	if identity.UserID != "kc-user-1" || identity.Email != "lea@mail.fr" {
		t.Errorf("identity = %+v", identity)
	}
}

func TestOIDCVerifierRejectsInvalidTokens(t *testing.T) {
	provider := newFakeProvider(t)
	verifier := NewOIDCVerifier(provider.server.URL, Audience)

	otherKey, err := rsa.GenerateKey(rand.Reader, 2048)
	if err != nil {
		t.Fatal(err)
	}

	cases := map[string]string{
		"expired":        provider.sign(t, Audience, time.Now().Add(-time.Hour), provider.key),
		"wrong audience": provider.sign(t, "account", time.Now().Add(time.Hour), provider.key),
		"wrong key":      provider.sign(t, Audience, time.Now().Add(time.Hour), otherKey),
		"garbage":        "not-a-token",
	}
	for name, raw := range cases {
		t.Run(name, func(t *testing.T) {
			if _, err := verifier.Verify(context.Background(), raw); !errors.Is(err, user.ErrInvalidToken) {
				t.Fatalf("err = %v, want ErrInvalidToken", err)
			}
		})
	}
}

func TestOIDCVerifierReportsUnavailableProvider(t *testing.T) {
	server := httptest.NewServer(http.NotFoundHandler())
	url := server.URL
	server.Close()

	verifier := NewOIDCVerifier(url, Audience)
	if _, err := verifier.Verify(context.Background(), "whatever"); !errors.Is(err, user.ErrAuthUnavailable) {
		t.Fatalf("err = %v, want ErrAuthUnavailable", err)
	}
}
