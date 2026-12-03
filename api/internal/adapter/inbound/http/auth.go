package httpapi

import (
	"context"
	"encoding/json"
	"errors"
	"log/slog"
	"net/http"
	"strings"
	"time"

	"salty/api/internal/app/account"
	"salty/api/internal/app/port"
	"salty/api/internal/domain/user"
)

const maxBodyBytes = 1 << 14

type AccountUseCases interface {
	Register(ctx context.Context, email, password string) (account.Session, error)
	Login(ctx context.Context, email, password string) (account.Session, error)
	Profile(ctx context.Context, identity user.Identity) (user.User, error)
}

type AuthSettings struct {
	OIDCIssuer   string
	OIDCClientID string
}

type AuthHandler struct {
	logger   *slog.Logger
	accounts AccountUseCases
	verifier port.TokenVerifier
	settings AuthSettings
}

func NewAuthHandler(logger *slog.Logger, accounts AccountUseCases, verifier port.TokenVerifier, settings AuthSettings) *AuthHandler {
	return &AuthHandler{logger: logger, accounts: accounts, verifier: verifier, settings: settings}
}

func (h *AuthHandler) oidc() bool {
	return h.settings.OIDCIssuer != ""
}

func (h *AuthHandler) Register(mux *http.ServeMux) {
	mux.HandleFunc("GET /v1/auth/config", h.config)
	mux.Handle("GET /v1/me", h.authenticate(http.HandlerFunc(h.me)))
	if !h.oidc() {
		mux.HandleFunc("POST /v1/auth/register", h.register)
		mux.HandleFunc("POST /v1/auth/login", h.login)
	}
}

type authConfigJSON struct {
	Mode     string `json:"mode"`
	Issuer   string `json:"issuer,omitempty"`
	ClientID string `json:"client_id,omitempty"`
}

type credentialsJSON struct {
	Email    string `json:"email"`
	Password string `json:"password"`
}

type userJSON struct {
	ID    string `json:"id"`
	Email string `json:"email"`
}

type sessionJSON struct {
	Token     string   `json:"token"`
	ExpiresAt string   `json:"expires_at"`
	User      userJSON `json:"user"`
}

func (h *AuthHandler) config(w http.ResponseWriter, _ *http.Request) {
	setCacheControl(w, time.Minute)
	if h.oidc() {
		writeJSON(w, http.StatusOK, authConfigJSON{Mode: "oidc", Issuer: h.settings.OIDCIssuer, ClientID: h.settings.OIDCClientID})
		return
	}
	writeJSON(w, http.StatusOK, authConfigJSON{Mode: "local"})
}

func (h *AuthHandler) register(w http.ResponseWriter, r *http.Request) {
	credentials, ok := decodeCredentials(w, r)
	if !ok {
		return
	}
	session, err := h.accounts.Register(r.Context(), credentials.Email, credentials.Password)
	if err != nil {
		h.writeFailure(w, r, err)
		return
	}
	writeJSON(w, http.StatusCreated, toSessionJSON(session))
}

func (h *AuthHandler) login(w http.ResponseWriter, r *http.Request) {
	credentials, ok := decodeCredentials(w, r)
	if !ok {
		return
	}
	session, err := h.accounts.Login(r.Context(), credentials.Email, credentials.Password)
	if err != nil {
		h.writeFailure(w, r, err)
		return
	}
	writeJSON(w, http.StatusOK, toSessionJSON(session))
}

func (h *AuthHandler) me(w http.ResponseWriter, r *http.Request) {
	identity, _ := IdentityFrom(r.Context())
	profile, err := h.accounts.Profile(r.Context(), identity)
	if err != nil {
		h.writeFailure(w, r, err)
		return
	}
	writeJSON(w, http.StatusOK, userJSON{ID: profile.ID, Email: profile.Email})
}

func (h *AuthHandler) authenticate(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		scheme, token, found := strings.Cut(r.Header.Get("Authorization"), " ")
		token = strings.TrimSpace(token)
		if !found || !strings.EqualFold(scheme, "Bearer") || token == "" {
			unauthorized(w)
			return
		}

		identity, err := h.verifier.Verify(r.Context(), token)
		switch {
		case errors.Is(err, user.ErrAuthUnavailable):
			h.logger.ErrorContext(r.Context(), "token verification unavailable",
				"request_id", RequestID(r.Context()),
				"error", err,
			)
			writeError(w, http.StatusServiceUnavailable, "authentication unavailable")
			return
		case err != nil:
			unauthorized(w)
			return
		}

		next.ServeHTTP(w, r.WithContext(context.WithValue(r.Context(), identityKey{}, identity)))
	})
}

type identityKey struct{}

func IdentityFrom(ctx context.Context) (user.Identity, bool) {
	identity, ok := ctx.Value(identityKey{}).(user.Identity)
	return identity, ok
}

func unauthorized(w http.ResponseWriter) {
	w.Header().Set("WWW-Authenticate", "Bearer")
	writeError(w, http.StatusUnauthorized, "unauthorized")
}

func (h *AuthHandler) writeFailure(w http.ResponseWriter, r *http.Request, err error) {
	switch {
	case errors.Is(err, user.ErrInvalidEmail), errors.Is(err, user.ErrWeakPassword):
		writeError(w, http.StatusBadRequest, err.Error())
	case errors.Is(err, user.ErrEmailTaken):
		writeError(w, http.StatusConflict, err.Error())
	case errors.Is(err, user.ErrInvalidCredentials):
		writeError(w, http.StatusUnauthorized, err.Error())
	case errors.Is(err, user.ErrInvalidToken):
		unauthorized(w)
	default:
		h.logger.ErrorContext(r.Context(), "account failure",
			"request_id", RequestID(r.Context()),
			"error", err,
		)
		writeError(w, http.StatusInternalServerError, "internal server error")
	}
}

func decodeCredentials(w http.ResponseWriter, r *http.Request) (credentialsJSON, bool) {
	var credentials credentialsJSON
	decoder := json.NewDecoder(http.MaxBytesReader(w, r.Body, maxBodyBytes))
	decoder.DisallowUnknownFields()
	if err := decoder.Decode(&credentials); err != nil {
		writeError(w, http.StatusBadRequest, "invalid request body")
		return credentialsJSON{}, false
	}
	return credentials, true
}

func toSessionJSON(session account.Session) sessionJSON {
	return sessionJSON{
		Token:     session.Token.Value,
		ExpiresAt: session.Token.ExpiresAt.UTC().Format(time.RFC3339),
		User:      userJSON{ID: session.User.ID, Email: session.User.Email},
	}
}
