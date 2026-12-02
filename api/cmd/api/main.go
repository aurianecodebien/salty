package main

import (
	"context"
	"errors"
	"fmt"
	"net"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	httpapi "salty/api/internal/adapter/inbound/http"
	"salty/api/internal/adapter/outbound/auth"
	"salty/api/internal/adapter/outbound/postgres"
	"salty/api/internal/adapter/outbound/tmdb"
	"salty/api/internal/app/account"
	"salty/api/internal/app/catalogue"
	"salty/api/internal/app/port"
	"salty/api/internal/platform/config"
	"salty/api/internal/platform/logger"
)

func main() {
	if err := run(); err != nil {
		fmt.Fprintln(os.Stderr, err)
		os.Exit(1)
	}
}

func run() error {
	cfg, err := config.Load(os.Getenv)
	if err != nil {
		return err
	}

	log := logger.New(os.Stdout, cfg.LogLevel)

	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()

	pool, err := postgres.NewPool(ctx, cfg.DatabaseURL)
	if err != nil {
		return fmt.Errorf("connect database: %w", err)
	}
	defer pool.Close()

	provider := tmdb.NewClient(cfg.TMDBBaseURL, cfg.TMDBToken, &http.Client{Timeout: 5 * time.Second})
	catalogueService := catalogue.NewService(provider, postgres.NewCacheStore(pool), catalogue.DefaultTTLs(), log)
	catalogueHandler := httpapi.NewCatalogueHandler(log, catalogueService, cfg.TMDBImageBaseURL)

	var (
		issuer   port.TokenIssuer
		verifier port.TokenVerifier
	)
	if cfg.OIDCIssuerURL != "" {
		verifier = auth.NewOIDCVerifier(cfg.OIDCIssuerURL, cfg.OIDCAudience)
	} else {
		local := auth.NewLocalTokens(cfg.AuthJWTSecret, cfg.AuthTokenTTL)
		issuer, verifier = local, local
	}

	accountService, err := account.NewService(postgres.NewUserStore(pool), auth.NewBcryptHasher(0), issuer)
	if err != nil {
		return err
	}
	authHandler := httpapi.NewAuthHandler(log, accountService, verifier, httpapi.AuthSettings{
		OIDCIssuer:   cfg.OIDCIssuerURL,
		OIDCClientID: cfg.OIDCClientID,
	})

	server := &http.Server{
		Addr:              net.JoinHostPort("", cfg.Port),
		Handler:           httpapi.NewRouter(log, pool, catalogueHandler, authHandler),
		ReadHeaderTimeout: 5 * time.Second,
		ReadTimeout:       15 * time.Second,
		WriteTimeout:      30 * time.Second,
		IdleTimeout:       60 * time.Second,
	}

	errs := make(chan error, 1)
	go func() {
		log.Info("server listening", "addr", server.Addr)
		errs <- server.ListenAndServe()
	}()

	select {
	case err := <-errs:
		if !errors.Is(err, http.ErrServerClosed) {
			return err
		}
	case <-ctx.Done():
		log.Info("shutting down")
	}

	shutdownCtx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	return server.Shutdown(shutdownCtx)
}
