package port

import (
	"context"

	"salty/api/internal/domain/movie"
)

type MovieProvider interface {
	Trending(ctx context.Context, language, window string, page int) (movie.Page, error)
	Popular(ctx context.Context, language string, page int) (movie.Page, error)
	Search(ctx context.Context, language string, filter movie.Filter) (movie.Page, error)
	Discover(ctx context.Context, language string, filter movie.Filter) (movie.Page, error)
	Details(ctx context.Context, language string, id int) (movie.Details, error)
	Genres(ctx context.Context, language string) ([]movie.Genre, error)
}
