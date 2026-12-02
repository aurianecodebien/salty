package config

import (
	"log/slog"
	"testing"
)

func env(values map[string]string) func(string) string {
	return func(key string) string { return values[key] }
}

func TestLoadDefaults(t *testing.T) {
	cfg, err := Load(env(map[string]string{"DATABASE_URL": "postgres://localhost/salty", "TMDB_API_TOKEN": "token"}))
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
		"DATABASE_URL":   "postgres://localhost/salty",
		"TMDB_API_TOKEN": "token",
		"API_PORT":       "9000",
		"LOG_LEVEL":      "debug",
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
		"missing database url": {"TMDB_API_TOKEN": "x"},
		"missing tmdb token":   {"DATABASE_URL": "x"},
		"invalid port":         {"DATABASE_URL": "x", "TMDB_API_TOKEN": "x", "API_PORT": "abc"},
		"invalid log level":    {"DATABASE_URL": "x", "TMDB_API_TOKEN": "x", "LOG_LEVEL": "loud"},
	}
	for name, values := range tests {
		t.Run(name, func(t *testing.T) {
			if _, err := Load(env(values)); err == nil {
				t.Fatal("expected an error")
			}
		})
	}
}
