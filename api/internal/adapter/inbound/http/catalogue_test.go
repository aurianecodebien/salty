package httpapi

import (
	"context"
	"encoding/json"
	"errors"
	"net/http"
	"testing"

	"salty/api/internal/domain/movie"
)

type fakeCatalogue struct {
	err    error
	page   movie.Page
	filter movie.Filter
	lang   string
	window string
	id     int
}

func (f *fakeCatalogue) Trending(_ context.Context, language, window string, _ int) (movie.Page, error) {
	f.lang, f.window = language, window
	return f.page, f.err
}

func (f *fakeCatalogue) Popular(_ context.Context, language string, _ int) (movie.Page, error) {
	f.lang = language
	return f.page, f.err
}

func (f *fakeCatalogue) Search(_ context.Context, language string, filter movie.Filter) (movie.Page, error) {
	f.lang, f.filter = language, filter
	return f.page, f.err
}

func (f *fakeCatalogue) Details(_ context.Context, language string, id int) (movie.Details, error) {
	f.lang, f.id = language, id
	return movie.Details{
		Summary:    movie.Summary{ID: id, Title: "Alien", PosterPath: "/p.jpg"},
		Genres:     []movie.Genre{{ID: 27, Name: "Horreur"}},
		Cast:       []movie.CastMember{{Name: "Ripley", ProfilePath: "/c.jpg"}, {Name: "Dallas"}},
		TrailerKey: "abc",
	}, f.err
}

func (f *fakeCatalogue) Genres(_ context.Context, language string) ([]movie.Genre, error) {
	f.lang = language
	return []movie.Genre{{ID: 28, Name: "Action"}}, f.err
}

func catalogueRouter(f *fakeCatalogue) http.Handler {
	handler := NewCatalogueHandler(discardLogger(), f, "https://img.test/t/p/")
	return NewRouter(discardLogger(), fakeChecker{}, handler)
}

func TestTrendingResponse(t *testing.T) {
	f := &fakeCatalogue{page: movie.Page{
		Page: 1, TotalPages: 5, TotalResults: 100,
		Items: []movie.Summary{{ID: 1, Title: "Alien", PosterPath: "/p.jpg"}},
	}}
	rec := do(t, catalogueRouter(f), http.MethodGet, "/v1/movies/trending?window=week&language=en-US")

	if rec.Code != http.StatusOK {
		t.Fatalf("status = %d", rec.Code)
	}
	if f.window != "week" || f.lang != "en-US" {
		t.Errorf("window = %q, language = %q", f.window, f.lang)
	}
	if got := rec.Header().Get("Cache-Control"); got != "public, max-age=300" {
		t.Errorf("cache-control = %q", got)
	}

	var body pageJSON
	if err := json.Unmarshal(rec.Body.Bytes(), &body); err != nil {
		t.Fatal(err)
	}
	if body.TotalPages != 5 || len(body.Results) != 1 {
		t.Fatalf("unexpected body: %+v", body)
	}
	if body.Results[0].PosterURL != "https://img.test/t/p/w500/p.jpg" {
		t.Errorf("poster url = %q", body.Results[0].PosterURL)
	}
	if body.Results[0].BackdropURL != "" {
		t.Errorf("backdrop url = %q", body.Results[0].BackdropURL)
	}
	if body.Results[0].GenreIDs == nil {
		t.Error("genre ids must be an empty array, not null")
	}
}

func TestTrendingDefaults(t *testing.T) {
	f := &fakeCatalogue{}
	rec := do(t, catalogueRouter(f), http.MethodGet, "/v1/movies/trending")
	if rec.Code != http.StatusOK {
		t.Fatalf("status = %d", rec.Code)
	}
	if f.window != "day" || f.lang != "fr-FR" {
		t.Errorf("window = %q, language = %q", f.window, f.lang)
	}
}

func TestSearchParams(t *testing.T) {
	f := &fakeCatalogue{}
	rec := do(t, catalogueRouter(f), http.MethodGet, "/v1/movies?query=alien&genre=27&year=1979&min_rating=7.5&page=2")
	if rec.Code != http.StatusOK {
		t.Fatalf("status = %d", rec.Code)
	}
	want := movie.Filter{Query: "alien", GenreID: 27, Year: 1979, MinRating: 7.5, Page: 2}
	if f.filter != want {
		t.Errorf("filter = %+v, want %+v", f.filter, want)
	}
}

func TestDetailsResponse(t *testing.T) {
	f := &fakeCatalogue{}
	rec := do(t, catalogueRouter(f), http.MethodGet, "/v1/movies/348")
	if rec.Code != http.StatusOK {
		t.Fatalf("status = %d", rec.Code)
	}
	if f.id != 348 {
		t.Errorf("id = %d", f.id)
	}

	var body movieDetailsJSON
	if err := json.Unmarshal(rec.Body.Bytes(), &body); err != nil {
		t.Fatal(err)
	}
	if body.Title != "Alien" || body.TrailerKey != "abc" || len(body.Genres) != 1 {
		t.Errorf("unexpected body: %+v", body)
	}
	if body.Cast[0].ProfileURL != "https://img.test/t/p/w185/c.jpg" || body.Cast[1].ProfileURL != "" {
		t.Errorf("cast = %+v", body.Cast)
	}
}

func TestGenresResponse(t *testing.T) {
	rec := do(t, catalogueRouter(&fakeCatalogue{}), http.MethodGet, "/v1/genres")
	if rec.Code != http.StatusOK {
		t.Fatalf("status = %d", rec.Code)
	}
	var body genresJSON
	if err := json.Unmarshal(rec.Body.Bytes(), &body); err != nil {
		t.Fatal(err)
	}
	if len(body.Genres) != 1 || body.Genres[0].Name != "Action" {
		t.Errorf("genres = %+v", body.Genres)
	}
}

func TestInvalidParameters(t *testing.T) {
	paths := []string{
		"/v1/movies/trending?window=month",
		"/v1/movies/trending?page=0",
		"/v1/movies/trending?page=501",
		"/v1/movies/trending?language=french",
		"/v1/movies/popular?page=abc",
		"/v1/movies?genre=-1",
		"/v1/movies?year=1700",
		"/v1/movies?min_rating=11",
		"/v1/movies?min_rating=high",
		"/v1/movies/abc",
		"/v1/movies/0",
		"/v1/genres?language=xx_YY",
	}
	for _, path := range paths {
		t.Run(path, func(t *testing.T) {
			f := &fakeCatalogue{}
			rec := do(t, catalogueRouter(f), http.MethodGet, path)
			if rec.Code != http.StatusBadRequest {
				t.Fatalf("status = %d, want 400", rec.Code)
			}
		})
	}
}

func TestErrorMapping(t *testing.T) {
	tests := map[string]struct {
		err  error
		want int
	}{
		"not found":    {movie.ErrNotFound, http.StatusNotFound},
		"rate limited": {movie.ErrRateLimited, http.StatusServiceUnavailable},
		"unavailable":  {movie.ErrUnavailable, http.StatusBadGateway},
		"unknown":      {errors.New("boom"), http.StatusInternalServerError},
	}
	for name, tc := range tests {
		t.Run(name, func(t *testing.T) {
			rec := do(t, catalogueRouter(&fakeCatalogue{err: tc.err}), http.MethodGet, "/v1/movies/popular")
			if rec.Code != tc.want {
				t.Fatalf("status = %d, want %d", rec.Code, tc.want)
			}
			if rec.Header().Get("Cache-Control") != "" {
				t.Error("errors must not set cache-control")
			}
		})
	}
}

func TestStaticRoutesTakePrecedenceOverID(t *testing.T) {
	f := &fakeCatalogue{}
	rec := do(t, catalogueRouter(f), http.MethodGet, "/v1/movies/popular")
	if rec.Code != http.StatusOK {
		t.Fatalf("status = %d", rec.Code)
	}
	if f.id != 0 {
		t.Errorf("popular was routed to details with id %d", f.id)
	}
}
