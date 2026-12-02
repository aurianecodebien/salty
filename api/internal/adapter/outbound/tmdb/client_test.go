package tmdb

import (
	"context"
	"errors"
	"net/http"
	"net/http/httptest"
	"sync/atomic"
	"testing"
	"time"

	"salty/api/internal/domain/movie"
)

func newTestClient(handler http.Handler) (*Client, func()) {
	server := httptest.NewServer(handler)
	client := NewClient(server.URL, "secret-token", server.Client())
	client.retryDelay = time.Millisecond
	return client, server.Close
}

const pageBody = `{
	"page": 2,
	"total_pages": 10,
	"total_results": 200,
	"results": [
		{"id": 1, "title": "Alien", "overview": "In space", "release_date": "1979-05-25", "poster_path": "/a.jpg", "backdrop_path": null, "vote_average": 8.1, "vote_count": 1000, "genre_ids": [27, 878]}
	]
}`

func TestTrendingMapsPageAndSendsRequest(t *testing.T) {
	var gotPath, gotAuth, gotLanguage, gotPage string
	client, closeServer := newTestClient(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		gotPath = r.URL.Path
		gotAuth = r.Header.Get("Authorization")
		gotLanguage = r.URL.Query().Get("language")
		gotPage = r.URL.Query().Get("page")
		_, _ = w.Write([]byte(pageBody))
	}))
	defer closeServer()

	page, err := client.Trending(context.Background(), "fr-FR", "week", 2)
	if err != nil {
		t.Fatal(err)
	}

	if gotPath != "/trending/movie/week" {
		t.Errorf("path = %q", gotPath)
	}
	if gotAuth != "Bearer secret-token" {
		t.Errorf("authorization = %q", gotAuth)
	}
	if gotLanguage != "fr-FR" || gotPage != "2" {
		t.Errorf("language = %q, page = %q", gotLanguage, gotPage)
	}
	if page.Page != 2 || page.TotalPages != 10 || page.TotalResults != 200 {
		t.Errorf("unexpected paging: %+v", page)
	}
	if len(page.Items) != 1 {
		t.Fatalf("items = %d, want 1", len(page.Items))
	}
	item := page.Items[0]
	if item.ID != 1 || item.Title != "Alien" || item.PosterPath != "/a.jpg" || item.BackdropPath != "" {
		t.Errorf("unexpected item: %+v", item)
	}
	if len(item.GenreIDs) != 2 || item.GenreIDs[0] != 27 {
		t.Errorf("genre ids = %v", item.GenreIDs)
	}
}

func TestSearchParams(t *testing.T) {
	var query map[string][]string
	var path string
	client, closeServer := newTestClient(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		path = r.URL.Path
		query = r.URL.Query()
		_, _ = w.Write([]byte(pageBody))
	}))
	defer closeServer()

	_, err := client.Search(context.Background(), "en-US", movie.Filter{Query: "alien", Year: 1979, Page: 1})
	if err != nil {
		t.Fatal(err)
	}
	if path != "/search/movie" {
		t.Errorf("path = %q", path)
	}
	if query["query"][0] != "alien" || query["year"][0] != "1979" {
		t.Errorf("query = %v", query)
	}
}

func TestDiscoverParams(t *testing.T) {
	var query map[string][]string
	var path string
	client, closeServer := newTestClient(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		path = r.URL.Path
		query = r.URL.Query()
		_, _ = w.Write([]byte(pageBody))
	}))
	defer closeServer()

	_, err := client.Discover(context.Background(), "fr-FR", movie.Filter{GenreID: 27, Year: 1979, MinRating: 7.5, Page: 3})
	if err != nil {
		t.Fatal(err)
	}
	if path != "/discover/movie" {
		t.Errorf("path = %q", path)
	}
	want := map[string]string{
		"with_genres":          "27",
		"primary_release_year": "1979",
		"vote_average.gte":     "7.5",
		"vote_count.gte":       "50",
		"page":                 "3",
		"sort_by":              "popularity.desc",
	}
	for key, value := range want {
		if got := query[key]; len(got) != 1 || got[0] != value {
			t.Errorf("%s = %v, want %s", key, got, value)
		}
	}
}

func TestDetailsMapsCastAndTrailer(t *testing.T) {
	var query map[string][]string
	client, closeServer := newTestClient(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		query = r.URL.Query()
		_, _ = w.Write([]byte(`{
			"id": 348,
			"title": "Alien",
			"overview": "In space",
			"release_date": "1979-05-25",
			"poster_path": "/a.jpg",
			"vote_average": 8.1,
			"vote_count": 1000,
			"runtime": 117,
			"tagline": "In space no one can hear you scream.",
			"genres": [{"id": 27, "name": "Horreur"}, {"id": 878, "name": "Science-Fiction"}],
			"credits": {"cast": [
				{"name": "Sigourney Weaver", "character": "Ripley", "profile_path": "/s.jpg"},
				{"name": "Tom Skerritt", "character": "Dallas", "profile_path": null}
			]},
			"videos": {"results": [
				{"key": "teaser", "site": "YouTube", "type": "Teaser", "official": true},
				{"key": "unofficial", "site": "YouTube", "type": "Trailer", "official": false},
				{"key": "official", "site": "YouTube", "type": "Trailer", "official": true}
			]}
		}`))
	}))
	defer closeServer()

	details, err := client.Details(context.Background(), "fr-FR", 348)
	if err != nil {
		t.Fatal(err)
	}

	if query["append_to_response"][0] != "credits,videos" {
		t.Errorf("append_to_response = %v", query["append_to_response"])
	}
	if query["include_video_language"][0] != "fr,en,null" {
		t.Errorf("include_video_language = %v", query["include_video_language"])
	}
	if details.ID != 348 || details.Runtime != 117 || details.Tagline == "" {
		t.Errorf("unexpected details: %+v", details)
	}
	if len(details.Genres) != 2 || details.Genres[0].Name != "Horreur" {
		t.Errorf("genres = %+v", details.Genres)
	}
	if len(details.GenreIDs) != 2 || details.GenreIDs[1] != 878 {
		t.Errorf("genre ids = %v", details.GenreIDs)
	}
	if len(details.Cast) != 2 || details.Cast[0].Character != "Ripley" || details.Cast[1].ProfilePath != "" {
		t.Errorf("cast = %+v", details.Cast)
	}
	if details.TrailerKey != "official" {
		t.Errorf("trailer key = %q", details.TrailerKey)
	}
}

func TestGenres(t *testing.T) {
	client, closeServer := newTestClient(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		_, _ = w.Write([]byte(`{"genres": [{"id": 28, "name": "Action"}]}`))
	}))
	defer closeServer()

	genres, err := client.Genres(context.Background(), "fr-FR")
	if err != nil {
		t.Fatal(err)
	}
	if len(genres) != 1 || genres[0].ID != 28 || genres[0].Name != "Action" {
		t.Errorf("genres = %+v", genres)
	}
}

func TestNotFound(t *testing.T) {
	client, closeServer := newTestClient(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusNotFound)
	}))
	defer closeServer()

	_, err := client.Details(context.Background(), "fr-FR", 1)
	if !errors.Is(err, movie.ErrNotFound) {
		t.Fatalf("err = %v, want ErrNotFound", err)
	}
}

func TestRetriesServerErrors(t *testing.T) {
	var calls atomic.Int32
	client, closeServer := newTestClient(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if calls.Add(1) < 3 {
			w.WriteHeader(http.StatusBadGateway)
			return
		}
		_, _ = w.Write([]byte(pageBody))
	}))
	defer closeServer()

	if _, err := client.Popular(context.Background(), "fr-FR", 1); err != nil {
		t.Fatal(err)
	}
	if calls.Load() != 3 {
		t.Errorf("calls = %d, want 3", calls.Load())
	}
}

func TestRateLimitedAfterRetries(t *testing.T) {
	var calls atomic.Int32
	client, closeServer := newTestClient(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		calls.Add(1)
		w.WriteHeader(http.StatusTooManyRequests)
	}))
	defer closeServer()

	_, err := client.Popular(context.Background(), "fr-FR", 1)
	if !errors.Is(err, movie.ErrRateLimited) {
		t.Fatalf("err = %v, want ErrRateLimited", err)
	}
	if calls.Load() != 3 {
		t.Errorf("calls = %d, want 3", calls.Load())
	}
}

func TestUnauthorizedIsNotRetried(t *testing.T) {
	var calls atomic.Int32
	client, closeServer := newTestClient(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		calls.Add(1)
		w.WriteHeader(http.StatusUnauthorized)
	}))
	defer closeServer()

	_, err := client.Popular(context.Background(), "fr-FR", 1)
	if !errors.Is(err, movie.ErrUnavailable) {
		t.Fatalf("err = %v, want ErrUnavailable", err)
	}
	if calls.Load() != 1 {
		t.Errorf("calls = %d, want 1", calls.Load())
	}
}

func TestContextCancellation(t *testing.T) {
	client, closeServer := newTestClient(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		<-r.Context().Done()
	}))
	defer closeServer()

	ctx, cancel := context.WithTimeout(context.Background(), 20*time.Millisecond)
	defer cancel()

	_, err := client.Popular(ctx, "fr-FR", 1)
	if !errors.Is(err, context.DeadlineExceeded) {
		t.Fatalf("err = %v, want deadline exceeded", err)
	}
}
