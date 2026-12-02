package main

import (
	"context"
	"fmt"
	"os"
	"os/signal"
	"syscall"

	"salty/api/internal/adapter/outbound/postgres"
	"salty/api/internal/platform/config"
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

	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()

	return postgres.Migrate(ctx, cfg.DatabaseURL)
}
