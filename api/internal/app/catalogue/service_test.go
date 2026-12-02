package catalogue

import (
	"context"
	"errors"
	"io"
	"log/slog"
	"testing"
	"time"

	"salty/api/internal/app/port"
	"salty/api/internal/domain/movie"
)

type fakeProvider struct {
	trendingCalls int
	searchCalls   int
	discoverCalls int
	detailsCalls  int
	err           error
	page          movie.Page
	details       movie.Details
}

func (f *fakeProvider) Trending(context.Context, string, string, int) (movie.Page, error) {
	f.trendingCalls++
	return f.page, f.err
}

func (f *fakeProvider) Popular(context.Context, string, int) (movie.Page, error) {
	return f.page, f.err
}

func (f *fakeProvider) Search(context.Context, string, movie.Filter) (movie.Page, error) {
	f.searchCalls++
	return f.page, f.err
}

func (f *fakeProvider) Discover(context.Context, string, movie.Filter) (movie.Page, error) {
	f.discoverCalls++
	return f.page, f.err
}

func (f *fakeProvider) Details(context.Context, string, int) (movie.Details, error) {
	f.detailsCalls++
	return f.details, f.err
}

func (f *fakeProvider) Genres(context.Context, string) ([]movie.Genre, error) {
	return []movie.Genre{{ID: 1, Name: "Action"}}, f.err
}

type fakeCache struct {
	entries  map[string]port.CacheEntry
	getErr   error
	setErr   error
	setCalls int
}

func newFakeCache() *fakeCache {
	return &fakeCache{entries: map[string]port.CacheEntry{}}
}

func (c *fakeCache) Get(_ context.Context, key string) (port.CacheEntry, bool, error) {
	if c.getErr != nil {
		return port.CacheEntry{}, false, c.getErr
	}
	entry, ok := c.entries[key]
	return entry, ok, nil
}

func (c *fakeCache) Set(_ context.Context, key string, value []byte, ttl time.Duration) error {
	c.setCalls++
	if c.setErr != nil {
		return c.setErr
	}
	c.entries[key] = port.CacheEntry{Value: value, ExpiresAt: time.Now().Add(ttl)}
	return nil
}

func newTestService(provider *fakeProvider, cache *fakeCache, now *time.Time) *Service {
	service := NewService(provider, cache, DefaultTTLs(), slog.New(slog.NewTextHandler(io.Discard, nil)))
	service.now = func() time.Time { return *now }
	return service
}

func samplePage() movie.Page {
	return movie.Page{
		Page:       1,
		TotalPages: 1,
		Items: []movie.Summary{
			{ID: 1, Title: "A", VoteAverage: 8, GenreIDs: []int{27}},
			{ID: 2, Title: "B", VoteAverage: 5, GenreIDs: []int{27}},
			{ID: 3, Title: "C", VoteAverage: 9, GenreIDs: []int{35}},
		},
	}
}

func TestCacheHitAvoidsProvider(t *testing.T) {
	now := time.Now()
	provider := &fakeProvider{page: samplePage()}
	service := newTestService(provider, newFakeCache(), &now)

	for range 3 {
		page, err := service.Trending(context.Background(), "fr-FR", "day", 1)
		if err != nil {
			t.Fatal(err)
		}
		if len(page.Items) != 3 {
			t.Fatalf("items = %d, want 3", len(page.Items))
		}
	}
	if provider.trendingCalls != 1 {
		t.Errorf("provider calls = %d, want 1", provider.trendingCalls)
	}
}

func TestExpiredEntryIsRefetched(t *testing.T) {
	now := time.Now()
	provider := &fakeProvider{page: samplePage()}
	service := newTestService(provider, newFakeCache(), &now)

	if _, err := service.Trending(context.Background(), "fr-FR", "day", 1); err != nil {
		t.Fatal(err)
	}
	now = now.Add(2 * time.Hour)
	if _, err := service.Trending(context.Background(), "fr-FR", "day", 1); err != nil {
		t.Fatal(err)
	}
	if provider.trendingCalls != 2 {
		t.Errorf("provider calls = %d, want 2", provider.trendingCalls)
	}
}

func TestStaleEntryServedWhenProviderFails(t *testing.T) {
	now := time.Now()
	provider := &fakeProvider{page: samplePage()}
	service := newTestService(provider, newFakeCache(), &now)

	if _, err := service.Trending(context.Background(), "fr-FR", "day", 1); err != nil {
		t.Fatal(err)
	}
	now = now.Add(2 * time.Hour)
	provider.err = movie.ErrUnavailable

	page, err := service.Trending(context.Background(), "fr-FR", "day", 1)
	if err != nil {
		t.Fatalf("expected stale entry, got %v", err)
	}
	if len(page.Items) != 3 {
		t.Errorf("items = %d, want 3", len(page.Items))
	}
}

func TestNotFoundIsNeverServedStale(t *testing.T) {
	now := time.Now()
	provider := &fakeProvider{details: movie.Details{Summary: movie.Summary{ID: 1, Title: "A"}}}
	service := newTestService(provider, newFakeCache(), &now)

	if _, err := service.Details(context.Background(), "fr-FR", 1); err != nil {
		t.Fatal(err)
	}
	now = now.Add(48 * time.Hour)
	provider.err = movie.ErrNotFound

	_, err := service.Details(context.Background(), "fr-FR", 1)
	if !errors.Is(err, movie.ErrNotFound) {
		t.Fatalf("err = %v, want ErrNotFound", err)
	}
}

func TestProviderErrorWithoutCacheIsReturned(t *testing.T) {
	now := time.Now()
	provider := &fakeProvider{err: movie.ErrUnavailable}
	service := newTestService(provider, newFakeCache(), &now)

	_, err := service.Trending(context.Background(), "fr-FR", "day", 1)
	if !errors.Is(err, movie.ErrUnavailable) {
		t.Fatalf("err = %v, want ErrUnavailable", err)
	}
}

func TestCacheFailuresDoNotBreakRequests(t *testing.T) {
	now := time.Now()
	provider := &fakeProvider{page: samplePage()}
	cache := newFakeCache()
	cache.getErr = errors.New("read failed")
	cache.setErr = errors.New("write failed")
	service := newTestService(provider, cache, &now)

	page, err := service.Trending(context.Background(), "fr-FR", "day", 1)
	if err != nil {
		t.Fatal(err)
	}
	if len(page.Items) != 3 {
		t.Errorf("items = %d, want 3", len(page.Items))
	}
}

func TestCorruptedEntryIsRefetched(t *testing.T) {
	now := time.Now()
	provider := &fakeProvider{page: samplePage()}
	cache := newFakeCache()
	cache.entries["trending:fr-FR:day:1"] = port.CacheEntry{Value: []byte("not json"), ExpiresAt: now.Add(time.Hour)}
	service := newTestService(provider, cache, &now)

	if _, err := service.Trending(context.Background(), "fr-FR", "day", 1); err != nil {
		t.Fatal(err)
	}
	if provider.trendingCalls != 1 {
		t.Errorf("provider calls = %d, want 1", provider.trendingCalls)
	}
}

func TestSearchWithQueryFiltersResults(t *testing.T) {
	now := time.Now()
	provider := &fakeProvider{page: samplePage()}
	service := newTestService(provider, newFakeCache(), &now)

	page, err := service.Search(context.Background(), "fr-FR", movie.Filter{Query: " alien ", GenreID: 27, MinRating: 7, Page: 1})
	if err != nil {
		t.Fatal(err)
	}
	if provider.searchCalls != 1 || provider.discoverCalls != 0 {
		t.Errorf("search = %d, discover = %d", provider.searchCalls, provider.discoverCalls)
	}
	if len(page.Items) != 1 || page.Items[0].ID != 1 {
		t.Errorf("items = %+v", page.Items)
	}
}

func TestSearchWithoutQueryUsesDiscover(t *testing.T) {
	now := time.Now()
	provider := &fakeProvider{page: samplePage()}
	service := newTestService(provider, newFakeCache(), &now)

	page, err := service.Search(context.Background(), "fr-FR", movie.Filter{GenreID: 27, Page: 1})
	if err != nil {
		t.Fatal(err)
	}
	if provider.discoverCalls != 1 || provider.searchCalls != 0 {
		t.Errorf("search = %d, discover = %d", provider.searchCalls, provider.discoverCalls)
	}
	if len(page.Items) != 3 {
		t.Errorf("items = %d, want 3", len(page.Items))
	}
}

func TestDifferentLanguagesUseDifferentEntries(t *testing.T) {
	now := time.Now()
	provider := &fakeProvider{page: samplePage()}
	service := newTestService(provider, newFakeCache(), &now)

	if _, err := service.Trending(context.Background(), "fr-FR", "day", 1); err != nil {
		t.Fatal(err)
	}
	if _, err := service.Trending(context.Background(), "en-US", "day", 1); err != nil {
		t.Fatal(err)
	}
	if provider.trendingCalls != 2 {
		t.Errorf("provider calls = %d, want 2", provider.trendingCalls)
	}
}
