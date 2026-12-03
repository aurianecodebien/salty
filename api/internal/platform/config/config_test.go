package config

import (
	"log/slog"
	"testing"
)

const testSecret = "0123456789abcdef0123456789abcdef"

func env(values map[string]string) func(string) string {
	return func(key string) string { return values[key] }
}

func TestLoadDefaults(t *testing.T) {
	cfg, err := Load(env(map[string]string{"DATABASE_URL": "postgres://localhost/salty", "TMDB_API_TOKEN": "token", "AUTH_JWT_SECRET": testSecret}))
	if err != nil {
		t.Fatal(err)
	}
	if cfg.Port != "8080" {
		t.Errorf("port = %q, want 8080", cfg.Port)
	}
	if cfg.LogLevel != slog.LevelInfo {
		t.Errorf("log level = %v, want info", cfg.LogLevel)
	}
	if cfg.TMDBBaseURL != "https://api.themoviedb.org/3" {
		t.Errorf("tmdb base url = %q", cfg.TMDBBaseURL)
	}
	if cfg.TMDBImageBaseURL != "https://image.tmdb.org/t/p" {
		t.Errorf("tmdb image base url = %q", cfg.TMDBImageBaseURL)
	}
}

func TestLoadOverrides(t *testing.T) {
	cfg, err := Load(env(map[string]string{
		"DATABASE_URL":    "postgres://localhost/salty",
		"TMDB_API_TOKEN":  "token",
		"AUTH_JWT_SECRET": testSecret,
		"API_PORT":        "9000",
		"LOG_LEVEL":       "debug",
	}))
	if err != nil {
		t.Fatal(err)
	}
	if cfg.Port != "9000" {
		t.Errorf("port = %q, want 9000", cfg.Port)
	}
	if cfg.LogLevel != slog.LevelDebug {
		t.Errorf("log level = %v, want debug", cfg.LogLevel)
	}
}

func TestLoadErrors(t *testing.T) {
	tests := map[string]map[string]string{
		"missing database url": {"TMDB_API_TOKEN": "x", "AUTH_JWT_SECRET": testSecret},
		"missing tmdb token":   {"DATABASE_URL": "x", "AUTH_JWT_SECRET": testSecret},
		"invalid port":         {"DATABASE_URL": "x", "TMDB_API_TOKEN": "x", "AUTH_JWT_SECRET": testSecret, "API_PORT": "abc"},
		"invalid log level":    {"DATABASE_URL": "x", "TMDB_API_TOKEN": "x", "AUTH_JWT_SECRET": testSecret, "LOG_LEVEL": "loud"},
		"missing jwt secret":   {"DATABASE_URL": "x", "TMDB_API_TOKEN": "x"},
		"short jwt secret":     {"DATABASE_URL": "x", "TMDB_API_TOKEN": "x", "AUTH_JWT_SECRET": "short"},
		"invalid token ttl":    {"DATABASE_URL": "x", "TMDB_API_TOKEN": "x", "AUTH_JWT_SECRET": testSecret, "AUTH_TOKEN_TTL": "soon"},
		"invalid oidc issuer":  {"DATABASE_URL": "x", "TMDB_API_TOKEN": "x", "OIDC_ISSUER_URL": "not a url"},
	}
	for name, values := range tests {
		t.Run(name, func(t *testing.T) {
			if _, err := Load(env(values)); err == nil {
				t.Fatal("expected an error")
			}
		})
	}
}

func TestLoadOIDCModeDoesNotNeedASecret(t *testing.T) {
	cfg, err := Load(env(map[string]string{
		"DATABASE_URL":    "x",
		"TMDB_API_TOKEN":  "x",
		"OIDC_ISSUER_URL": "https://auth.example.com/realms/salty/",
	}))
	if err != nil {
		t.Fatal(err)
	}
	if cfg.OIDCIssuerURL != "https://auth.example.com/realms/salty" {
		t.Errorf("issuer = %q", cfg.OIDCIssuerURL)
	}
	if cfg.OIDCAudience != "salty-api" || cfg.OIDCClientID != "salty-web" {
		t.Errorf("audience = %q, client id = %q", cfg.OIDCAudience, cfg.OIDCClientID)
	}
}
