package config

import (
	"errors"
	"fmt"
	"log/slog"
	"strconv"
)

type Config struct {
	Port        string
	DatabaseURL string
	LogLevel    slog.Level

	TMDBToken        string
	TMDBBaseURL      string
	TMDBImageBaseURL string
}

func Load(getenv func(string) string) (Config, error) {
	cfg := Config{
		Port:        valueOr(getenv("API_PORT"), "8080"),
		DatabaseURL: getenv("DATABASE_URL"),

		TMDBToken:        getenv("TMDB_API_TOKEN"),
		TMDBBaseURL:      valueOr(getenv("TMDB_BASE_URL"), "https://api.themoviedb.org/3"),
		TMDBImageBaseURL: valueOr(getenv("TMDB_IMAGE_BASE_URL"), "https://image.tmdb.org/t/p"),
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
