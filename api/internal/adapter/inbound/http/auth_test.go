package httpapi

import (
	"context"
	"encoding/json"
	"errors"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"salty/api/internal/app/account"
	"salty/api/internal/app/port"
	"salty/api/internal/domain/user"
)

type fakeAccounts struct {
	registerErr error
	loginErr    error
	profileErr  error
	email       string
	password    string
	identity    user.Identity
}

func (f *fakeAccounts) Register(_ context.Context, email, password string) (account.Session, error) {
	f.email, f.password = email, password
	if f.registerErr != nil {
		return account.Session{}, f.registerErr
	}
	return fakeSession(email), nil
}

func (f *fakeAccounts) Login(_ context.Context, email, password string) (account.Session, error) {
	f.email, f.password = email, password
	if f.loginErr != nil {
		return account.Session{}, f.loginErr
	}
	return fakeSession(email), nil
}

func (f *fakeAccounts) Profile(_ context.Context, identity user.Identity) (user.User, error) {
	f.identity = identity
	if f.profileErr != nil {
		return user.User{}, f.profileErr
	}
	return user.User{ID: identity.UserID, Email: identity.Email}, nil
}

func fakeSession(email string) account.Session {
	return account.Session{
		Token: port.Token{Value: "signed-token", ExpiresAt: time.Date(2030, 1, 2, 3, 4, 5, 0, time.UTC)},
		User:  user.User{ID: "u-1", Email: email},
	}
}

type fakeVerifier struct{ err error }

func (f fakeVerifier) Verify(_ context.Context, raw string) (user.Identity, error) {
	if f.err != nil {
		return user.Identity{}, f.err
	}
	if raw != "good-token" {
		return user.Identity{}, user.ErrInvalidToken
	}
	return user.Identity{UserID: "u-1", Email: "a@b.co"}, nil
}

func authRouter(accounts *fakeAccounts, verifier fakeVerifier, settings AuthSettings) http.Handler {
	return NewRouter(discardLogger(), fakeChecker{}, NewAuthHandler(discardLogger(), accounts, verifier, settings))
}

func post(t *testing.T, handler http.Handler, path, body string) *httptest.ResponseRecorder {
	t.Helper()
	rec := httptest.NewRecorder()
	handler.ServeHTTP(rec, httptest.NewRequest(http.MethodPost, path, strings.NewReader(body)))
	return rec
}

func getWithAuth(t *testing.T, handler http.Handler, path, header string) *httptest.ResponseRecorder {
	t.Helper()
	req := httptest.NewRequest(http.MethodGet, path, nil)
	if header != "" {
		req.Header.Set("Authorization", header)
	}
	rec := httptest.NewRecorder()
	handler.ServeHTTP(rec, req)
	return rec
}

func TestAuthConfigLocal(t *testing.T) {
	rec := do(t, authRouter(&fakeAccounts{}, fakeVerifier{}, AuthSettings{}), http.MethodGet, "/v1/auth/config")
	if rec.Code != http.StatusOK {
		t.Fatalf("status = %d", rec.Code)
	}
	var body authConfigJSON
	if err := json.Unmarshal(rec.Body.Bytes(), &body); err != nil {
		t.Fatal(err)
	}
	if body.Mode != "local" || body.Issuer != "" {
		t.Errorf("body = %+v", body)
	}
}

func TestAuthConfigOIDC(t *testing.T) {
	settings := AuthSettings{OIDCIssuer: "https://auth.example.com/realms/salty", OIDCClientID: "salty-web"}
	rec := do(t, authRouter(&fakeAccounts{}, fakeVerifier{}, settings), http.MethodGet, "/v1/auth/config")
	var body authConfigJSON
	if err := json.Unmarshal(rec.Body.Bytes(), &body); err != nil {
		t.Fatal(err)
	}
	if body.Mode != "oidc" || body.Issuer != settings.OIDCIssuer || body.ClientID != "salty-web" {
		t.Errorf("body = %+v", body)
	}
}

func TestLocalEndpointsAreAbsentInOIDCMode(t *testing.T) {
	handler := authRouter(&fakeAccounts{}, fakeVerifier{}, AuthSettings{OIDCIssuer: "https://auth.example.com/realms/salty"})
	for _, path := range []string{"/v1/auth/register", "/v1/auth/login"} {
		if rec := post(t, handler, path, `{"email":"a@b.co","password":"correct-horse"}`); rec.Code != http.StatusNotFound {
			t.Errorf("%s status = %d, want 404", path, rec.Code)
		}
	}
}

func TestRegisterAndLoginResponses(t *testing.T) {
	accounts := &fakeAccounts{}
	handler := authRouter(accounts, fakeVerifier{}, AuthSettings{})

	rec := post(t, handler, "/v1/auth/register", `{"email":"a@b.co","password":"correct-horse"}`)
	if rec.Code != http.StatusCreated {
		t.Fatalf("register status = %d", rec.Code)
	}
	var session sessionJSON
	if err := json.Unmarshal(rec.Body.Bytes(), &session); err != nil {
		t.Fatal(err)
	}
	if session.Token != "signed-token" || session.ExpiresAt != "2030-01-02T03:04:05Z" || session.User.Email != "a@b.co" {
		t.Errorf("session = %+v", session)
	}
	if accounts.email != "a@b.co" || accounts.password != "correct-horse" {
		t.Errorf("credentials not forwarded: %q %q", accounts.email, accounts.password)
	}

	rec = post(t, handler, "/v1/auth/login", `{"email":"a@b.co","password":"correct-horse"}`)
	if rec.Code != http.StatusOK {
		t.Fatalf("login status = %d", rec.Code)
	}
}

func TestAuthErrorMapping(t *testing.T) {
	tests := map[string]struct {
		accounts *fakeAccounts
		path     string
		want     int
	}{
		"invalid email":       {&fakeAccounts{registerErr: user.ErrInvalidEmail}, "/v1/auth/register", http.StatusBadRequest},
		"weak password":       {&fakeAccounts{registerErr: user.ErrWeakPassword}, "/v1/auth/register", http.StatusBadRequest},
		"email taken":         {&fakeAccounts{registerErr: user.ErrEmailTaken}, "/v1/auth/register", http.StatusConflict},
		"invalid credentials": {&fakeAccounts{loginErr: user.ErrInvalidCredentials}, "/v1/auth/login", http.StatusUnauthorized},
		"unexpected":          {&fakeAccounts{loginErr: errors.New("boom")}, "/v1/auth/login", http.StatusInternalServerError},
	}
	for name, tc := range tests {
		t.Run(name, func(t *testing.T) {
			rec := post(t, authRouter(tc.accounts, fakeVerifier{}, AuthSettings{}), tc.path, `{"email":"a@b.co","password":"correct-horse"}`)
			if rec.Code != tc.want {
				t.Fatalf("status = %d, want %d", rec.Code, tc.want)
			}
		})
	}
}

func TestInvalidBodies(t *testing.T) {
	handler := authRouter(&fakeAccounts{}, fakeVerifier{}, AuthSettings{})
	bodies := map[string]string{
		"empty":         "",
		"not json":      "email=a@b.co",
		"unknown field": `{"email":"a@b.co","password":"correct-horse","admin":true}`,
		"too large":     `{"email":"a@b.co","password":"` + strings.Repeat("x", maxBodyBytes) + `"}`,
	}
	for name, body := range bodies {
		t.Run(name, func(t *testing.T) {
			if rec := post(t, handler, "/v1/auth/login", body); rec.Code != http.StatusBadRequest {
				t.Fatalf("status = %d, want 400", rec.Code)
			}
		})
	}
}

func TestMeRequiresValidBearerToken(t *testing.T) {
	handler := authRouter(&fakeAccounts{}, fakeVerifier{}, AuthSettings{})

	for name, header := range map[string]string{
		"missing":      "",
		"wrong scheme": "Basic good-token",
		"empty token":  "Bearer ",
		"bad token":    "Bearer nope",
	} {
		t.Run(name, func(t *testing.T) {
			rec := getWithAuth(t, handler, "/v1/me", header)
			if rec.Code != http.StatusUnauthorized {
				t.Fatalf("status = %d, want 401", rec.Code)
			}
			if rec.Header().Get("WWW-Authenticate") != "Bearer" {
				t.Error("missing WWW-Authenticate header")
			}
		})
	}
}

func TestMeReturnsProfile(t *testing.T) {
	accounts := &fakeAccounts{}
	rec := getWithAuth(t, authRouter(accounts, fakeVerifier{}, AuthSettings{}), "/v1/me", "bearer good-token")
	if rec.Code != http.StatusOK {
		t.Fatalf("status = %d", rec.Code)
	}
	var body userJSON
	if err := json.Unmarshal(rec.Body.Bytes(), &body); err != nil {
		t.Fatal(err)
	}
	if body.ID != "u-1" || body.Email != "a@b.co" {
		t.Errorf("body = %+v", body)
	}
	if accounts.identity.UserID != "u-1" {
		t.Errorf("identity = %+v", accounts.identity)
	}
}

func TestMeWhenVerifierIsUnavailable(t *testing.T) {
	handler := authRouter(&fakeAccounts{}, fakeVerifier{err: user.ErrAuthUnavailable}, AuthSettings{})
	if rec := getWithAuth(t, handler, "/v1/me", "Bearer good-token"); rec.Code != http.StatusServiceUnavailable {
		t.Fatalf("status = %d, want 503", rec.Code)
	}
}
