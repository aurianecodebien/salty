package httpapi

import (
	"context"
	"errors"
	"fmt"
	"log/slog"
	"net/http"
	"net/url"
	"regexp"
	"strconv"
	"strings"
	"time"

	"salty/api/internal/domain/movie"
)

const (
	defaultLanguage = "fr-FR"
	maxPage         = 500
	maxQueryLength  = 200
	minYear         = 1870
	maxYear         = 2100
)

var languagePattern = regexp.MustCompile(`^[a-z]{2}(-[A-Z]{2})?$`)

type CatalogueUseCases interface {
	Trending(ctx context.Context, language, window string, page int) (movie.Page, error)
	Popular(ctx context.Context, language string, page int) (movie.Page, error)
	Search(ctx context.Context, language string, filter movie.Filter) (movie.Page, error)
	Details(ctx context.Context, language string, id int) (movie.Details, error)
	Genres(ctx context.Context, language string) ([]movie.Genre, error)
}

type CatalogueHandler struct {
	logger   *slog.Logger
	useCases CatalogueUseCases
	images   imageURLs
}

func NewCatalogueHandler(logger *slog.Logger, useCases CatalogueUseCases, imageBaseURL string) *CatalogueHandler {
	return &CatalogueHandler{
		logger:   logger,
		useCases: useCases,
		images:   imageURLs{base: strings.TrimRight(imageBaseURL, "/")},
	}
}

func (h *CatalogueHandler) Register(mux *http.ServeMux) {
	mux.HandleFunc("GET /v1/movies/trending", h.trending)
	mux.HandleFunc("GET /v1/movies/popular", h.popular)
	mux.HandleFunc("GET /v1/movies/{id}", h.details)
	mux.HandleFunc("GET /v1/movies", h.search)
	mux.HandleFunc("GET /v1/genres", h.genres)
}

func (h *CatalogueHandler) trending(w http.ResponseWriter, r *http.Request) {
	q := r.URL.Query()

	language, err := languageParam(q)
	if err != nil {
		writeError(w, http.StatusBadRequest, err.Error())
		return
	}
	page, err := intParam(q, "page", 1, 1, maxPage)
	if err != nil {
		writeError(w, http.StatusBadRequest, err.Error())
		return
	}
	window := q.Get("window")
	if window == "" {
		window = "day"
	}
	if window != "day" && window != "week" {
		writeError(w, http.StatusBadRequest, "invalid window")
		return
	}

	result, err := h.useCases.Trending(r.Context(), language, window, page)
	if err != nil {
		h.writeFailure(w, r, err)
		return
	}
	setCacheControl(w, 5*time.Minute)
	writeJSON(w, http.StatusOK, h.images.page(result))
}

func (h *CatalogueHandler) popular(w http.ResponseWriter, r *http.Request) {
	q := r.URL.Query()

	language, err := languageParam(q)
	if err != nil {
		writeError(w, http.StatusBadRequest, err.Error())
		return
	}
	page, err := intParam(q, "page", 1, 1, maxPage)
	if err != nil {
		writeError(w, http.StatusBadRequest, err.Error())
		return
	}

	result, err := h.useCases.Popular(r.Context(), language, page)
	if err != nil {
		h.writeFailure(w, r, err)
		return
	}
	setCacheControl(w, 5*time.Minute)
	writeJSON(w, http.StatusOK, h.images.page(result))
}

func (h *CatalogueHandler) search(w http.ResponseWriter, r *http.Request) {
	q := r.URL.Query()

	language, err := languageParam(q)
	if err != nil {
		writeError(w, http.StatusBadRequest, err.Error())
		return
	}
	filter, err := filterParams(q)
	if err != nil {
		writeError(w, http.StatusBadRequest, err.Error())
		return
	}

	result, err := h.useCases.Search(r.Context(), language, filter)
	if err != nil {
		h.writeFailure(w, r, err)
		return
	}
	setCacheControl(w, time.Minute)
	writeJSON(w, http.StatusOK, h.images.page(result))
}

func (h *CatalogueHandler) details(w http.ResponseWriter, r *http.Request) {
	id, err := strconv.Atoi(r.PathValue("id"))
	if err != nil || id <= 0 {
		writeError(w, http.StatusBadRequest, "invalid id")
		return
	}
	language, err := languageParam(r.URL.Query())
	if err != nil {
		writeError(w, http.StatusBadRequest, err.Error())
		return
	}

	result, err := h.useCases.Details(r.Context(), language, id)
	if err != nil {
		h.writeFailure(w, r, err)
		return
	}
	setCacheControl(w, time.Hour)
	writeJSON(w, http.StatusOK, h.images.details(result))
}

func (h *CatalogueHandler) genres(w http.ResponseWriter, r *http.Request) {
	language, err := languageParam(r.URL.Query())
	if err != nil {
		writeError(w, http.StatusBadRequest, err.Error())
		return
	}

	result, err := h.useCases.Genres(r.Context(), language)
	if err != nil {
		h.writeFailure(w, r, err)
		return
	}
	setCacheControl(w, 24*time.Hour)
	writeJSON(w, http.StatusOK, genresJSON{Genres: toGenresJSON(result)})
}

func (h *CatalogueHandler) writeFailure(w http.ResponseWriter, r *http.Request, err error) {
	switch {
	case errors.Is(err, movie.ErrNotFound):
		writeError(w, http.StatusNotFound, "movie not found")
	case errors.Is(err, movie.ErrRateLimited):
		writeError(w, http.StatusServiceUnavailable, "catalogue temporarily unavailable")
	case errors.Is(err, movie.ErrUnavailable):
		h.logger.ErrorContext(r.Context(), "catalogue upstream failure",
			"request_id", RequestID(r.Context()),
			"error", err,
		)
		writeError(w, http.StatusBadGateway, "catalogue unavailable")
	default:
		h.logger.ErrorContext(r.Context(), "catalogue failure",
			"request_id", RequestID(r.Context()),
			"error", err,
		)
		writeError(w, http.StatusInternalServerError, "internal server error")
	}
}

func setCacheControl(w http.ResponseWriter, maxAge time.Duration) {
	w.Header().Set("Cache-Control", fmt.Sprintf("public, max-age=%d", int(maxAge.Seconds())))
}

func languageParam(q url.Values) (string, error) {
	language := q.Get("language")
	if language == "" {
		return defaultLanguage, nil
	}
	if !languagePattern.MatchString(language) {
		return "", errors.New("invalid language")
	}
	return language, nil
}

func filterParams(q url.Values) (movie.Filter, error) {
	var filter movie.Filter
	var err error

	filter.Query = strings.TrimSpace(q.Get("query"))
	if len(filter.Query) > maxQueryLength {
		return filter, errors.New("invalid query")
	}
	if filter.Page, err = intParam(q, "page", 1, 1, maxPage); err != nil {
		return filter, err
	}
	if filter.GenreID, err = intParam(q, "genre", 0, 1, 1<<31-1); err != nil {
		return filter, err
	}
	if filter.Year, err = intParam(q, "year", 0, minYear, maxYear); err != nil {
		return filter, err
	}
	if raw := q.Get("min_rating"); raw != "" {
		rating, parseErr := strconv.ParseFloat(raw, 64)
		if parseErr != nil || rating < 0 || rating > 10 {
			return filter, errors.New("invalid min_rating")
		}
		filter.MinRating = rating
	}
	return filter, nil
}

func intParam(q url.Values, name string, fallback, min, max int) (int, error) {
	raw := q.Get(name)
	if raw == "" {
		return fallback, nil
	}
	value, err := strconv.Atoi(raw)
	if err != nil || value < min || value > max {
		return 0, fmt.Errorf("invalid %s", name)
	}
	return value, nil
}
