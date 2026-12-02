package movie

import "errors"

var (
	ErrNotFound    = errors.New("movie not found")
	ErrRateLimited = errors.New("catalogue rate limited")
	ErrUnavailable = errors.New("catalogue unavailable")
)

type Genre struct {
	ID   int
	Name string
}

type Summary struct {
	ID           int
	Title        string
	Overview     string
	ReleaseDate  string
	PosterPath   string
	BackdropPath string
	VoteAverage  float64
	VoteCount    int
	GenreIDs     []int
}

type CastMember struct {
	Name        string
	Character   string
	ProfilePath string
}

type Details struct {
	Summary
	Genres     []Genre
	Runtime    int
	Tagline    string
	Cast       []CastMember
	TrailerKey string
}

type Page struct {
	Items        []Summary
	Page         int
	TotalPages   int
	TotalResults int
}

type Filter struct {
	Query     string
	GenreID   int
	Year      int
	MinRating float64
	Page      int
}
