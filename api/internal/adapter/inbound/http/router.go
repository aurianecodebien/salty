package httpapi

import (
	"log/slog"
	"net/http"

	"salty/api/internal/app/port"
)

func NewRouter(logger *slog.Logger, checker port.HealthChecker) http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /health", health)
	mux.HandleFunc("GET /ready", ready(checker))

	var handler http.Handler = mux
	handler = recoverPanics(logger)(handler)
	handler = logRequests(logger)(handler)
	handler = requestID(handler)
	return handler
}
