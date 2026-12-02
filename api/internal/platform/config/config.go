package config

import (
	"errors"
	"fmt"
	"log/slog"
	"net/url"
	"strconv"
	"strings"
	"time"
)

const minJWTSecretLength = 32

type Config struct {
	Port        string
	DatabaseURL string
	LogLevel    slog.Level

	TMDBToken        string
	TMDBBaseURL      string
	TMDBImageBaseURL string

	OIDCIssuerURL string
	OIDCAudience  string
	OIDCClientID  string
	AuthJWTSecret string
	AuthTokenTTL  time.Duration
}

func Load(getenv func(string) string) (Config, error) {
	cfg := Config{
		Port:        valueOr(getenv("API_PORT"), "8080"),
		DatabaseURL: getenv("DATABASE_URL"),

		TMDBToken:        getenv("TMDB_API_TOKEN"),
		TMDBBaseURL:      valueOr(getenv("TMDB_BASE_URL"), "https://api.themoviedb.org/3"),
		TMDBImageBaseURL: valueOr(getenv("TMDB_IMAGE_BASE_URL"), "https://image.tmdb.org/t/p"),

		OIDCIssuerURL: strings.TrimRight(getenv("OIDC_ISSUER_URL"), "/"),
		OIDCAudience:  valueOr(getenv("OIDC_AUDIENCE"), "salty-api"),
		OIDCClientID:  valueOr(getenv("OIDC_CLIENT_ID"), "salty-web"),
		AuthJWTSecret: getenv("AUTH_JWT_SECRET"),
	}

	if _, err := strconv.ParseUint(cfg.Port, 10, 16); err != nil {
		return Config{}, fmt.Errorf("invalid API_PORT %q", cfg.Port)
	}

	if cfg.DatabaseURL == "" {
		return Config{}, errors.New("DATABASE_URL is required")
	}

	if cfg.TMDBToken == "" {
		return Config{}, errors.New("TMDB_API_TOKEN is required")
	}

	ttl, err := time.ParseDuration(valueOr(getenv("AUTH_TOKEN_TTL"), "24h"))
	if err != nil || ttl <= 0 {
		return Config{}, errors.New("invalid AUTH_TOKEN_TTL")
	}
	cfg.AuthTokenTTL = ttl

	if cfg.OIDCIssuerURL != "" {
		issuer, err := url.Parse(cfg.OIDCIssuerURL)
		if err != nil || issuer.Scheme == "" || issuer.Host == "" {
			return Config{}, fmt.Errorf("invalid OIDC_ISSUER_URL %q", cfg.OIDCIssuerURL)
		}
	} else if len(cfg.AuthJWTSecret) < minJWTSecretLength {
		return Config{}, fmt.Errorf("AUTH_JWT_SECRET must be at least %d characters when OIDC_ISSUER_URL is not set", minJWTSecretLength)
	}

	if err := cfg.LogLevel.UnmarshalText([]byte(valueOr(getenv("LOG_LEVEL"), "info"))); err != nil {
		return Config{}, fmt.Errorf("invalid LOG_LEVEL: %w", err)
	}

	return cfg, nil
}

func valueOr(value, fallback string) string {
	if value == "" {
		return fallback
	}
	return value
}
