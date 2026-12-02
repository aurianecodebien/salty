package catalogue

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"log/slog"
	"slices"
	"strings"
	"time"

	"salty/api/internal/app/port"
	"salty/api/internal/domain/movie"
)

type TTLs struct {
	Trending time.Duration
	Popular  time.Duration
	Search   time.Duration
	Details  time.Duration
	Genres   time.Duration
}

func DefaultTTLs() TTLs {
	return TTLs{
		Trending: time.Hour,
		Popular:  time.Hour,
		Search:   15 * time.Minute,
		Details:  24 * time.Hour,
		Genres:   7 * 24 * time.Hour,
	}
}

type Service struct {
	provider port.MovieProvider
	cache    port.Cache
	ttls     TTLs
	logger   *slog.Logger
	now      func() time.Time
}

func NewService(provider port.MovieProvider, cache port.Cache, ttls TTLs, logger *slog.Logger) *Service {
	return &Service{
		provider: provider,
		cache:    cache,
		ttls:     ttls,
		logger:   logger,
		now:      time.Now,
	}
}

func (s *Service) Trending(ctx context.Context, language, window string, page int) (movie.Page, error) {
	key := fmt.Sprintf("trending:%s:%s:%d", language, window, page)
	return cached(ctx, s, key, s.ttls.Trending, func(ctx context.Context) (movie.Page, error) {
		return s.provider.Trending(ctx, language, window, page)
	})
}

func (s *Service) Popular(ctx context.Context, language string, page int) (movie.Page, error) {
	key := fmt.Sprintf("popular:%s:%d", language, page)
	return cached(ctx, s, key, s.ttls.Popular, func(ctx context.Context) (movie.Page, error) {
		return s.provider.Popular(ctx, language, page)
	})
}

func (s *Service) Search(ctx context.Context, language string, filter movie.Filter) (movie.Page, error) {
	filter.Query = strings.TrimSpace(filter.Query)
	key := fmt.Sprintf("search:%s:%d:%d:%.1f:%d:%s", language, filter.GenreID, filter.Year, filter.MinRating, filter.Page, strings.ToLower(filter.Query))
	return cached(ctx, s, key, s.ttls.Search, func(ctx context.Context) (movie.Page, error) {
		if filter.Query == "" {
			return s.provider.Discover(ctx, language, filter)
		}
		page, err := s.provider.Search(ctx, language, filter)
		if err != nil {
			return movie.Page{}, err
		}
		page.Items = applyFilter(page.Items, filter)
		return page, nil
	})
}

func (s *Service) Details(ctx context.Context, language string, id int) (movie.Details, error) {
	key := fmt.Sprintf("details:%s:%d", language, id)
	return cached(ctx, s, key, s.ttls.Details, func(ctx context.Context) (movie.Details, error) {
		return s.provider.Details(ctx, language, id)
	})
}

func (s *Service) Genres(ctx context.Context, language string) ([]movie.Genre, error) {
	key := fmt.Sprintf("genres:%s", language)
	return cached(ctx, s, key, s.ttls.Genres, func(ctx context.Context) ([]movie.Genre, error) {
		return s.provider.Genres(ctx, language)
	})
}

func applyFilter(items []movie.Summary, filter movie.Filter) []movie.Summary {
	filtered := make([]movie.Summary, 0, len(items))
	for _, item := range items {
		if filter.GenreID != 0 && !slices.Contains(item.GenreIDs, filter.GenreID) {
			continue
		}
		if item.VoteAverage < filter.MinRating {
			continue
		}
		filtered = append(filtered, item)
	}
	return filtered
}

func cached[T any](ctx context.Context, s *Service, key string, ttl time.Duration, fetch func(context.Context) (T, error)) (T, error) {
	var zero T

	entry, found, err := s.cache.Get(ctx, key)
	if err != nil {
		s.logger.WarnContext(ctx, "cache read failed", "key", key, "error", err)
		found = false
	}

	if found && s.now().Before(entry.ExpiresAt) {
		if value, ok := decode[T](ctx, s, key, entry.Value); ok {
			return value, nil
		}
	}

	value, err := fetch(ctx)
	if err == nil {
		store(ctx, s, key, ttl, value)
		return value, nil
	}

	if found && !errors.Is(err, movie.ErrNotFound) {
		if stale, ok := decode[T](ctx, s, key, entry.Value); ok {
			s.logger.WarnContext(ctx, "serving stale cache entry", "key", key, "error", err)
			return stale, nil
		}
	}

	return zero, err
}

func decode[T any](ctx context.Context, s *Service, key string, raw []byte) (T, bool) {
	var value T
	if err := json.Unmarshal(raw, &value); err != nil {
		s.logger.WarnContext(ctx, "cache decode failed", "key", key, "error", err)
		return value, false
	}
	return value, true
}

func store[T any](ctx context.Context, s *Service, key string, ttl time.Duration, value T) {
	raw, err := json.Marshal(value)
	if err != nil {
		s.logger.WarnContext(ctx, "cache encode failed", "key", key, "error", err)
		return
	}

	writeCtx, cancel := context.WithTimeout(context.WithoutCancel(ctx), 2*time.Second)
	defer cancel()

	if err := s.cache.Set(writeCtx, key, raw, ttl); err != nil {
		s.logger.WarnContext(ctx, "cache write failed", "key", key, "error", err)
	}
}
