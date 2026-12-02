package httpapi

import (
	"log/slog"
	"net/http"

	"salty/api/internal/app/port"
)

type Registrar interface {
	Register(mux *http.ServeMux)
}

func NewRouter(logger *slog.Logger, checker port.HealthChecker, registrars ...Registrar) http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /health", health)
	mux.HandleFunc("GET /ready", ready(checker))
	for _, registrar := range registrars {
		registrar.Register(mux)
	}

	var handler http.Handler = mux
	handler = recoverPanics(logger)(handler)
	handler = logRequests(logger)(handler)
	handler = requestID(handler)
	return handler
}
