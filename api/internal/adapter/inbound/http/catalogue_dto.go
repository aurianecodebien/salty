package httpapi

import "salty/api/internal/domain/movie"

const (
	posterSize   = "w500"
	backdropSize = "w780"
	profileSize  = "w185"
)

type movieSummaryJSON struct {
	ID          int     `json:"id"`
	Title       string  `json:"title"`
	Overview    string  `json:"overview"`
	ReleaseDate string  `json:"release_date"`
	PosterURL   string  `json:"poster_url,omitempty"`
	BackdropURL string  `json:"backdrop_url,omitempty"`
	VoteAverage float64 `json:"vote_average"`
	VoteCount   int     `json:"vote_count"`
	GenreIDs    []int   `json:"genre_ids"`
}

type pageJSON struct {
	Page         int                `json:"page"`
	TotalPages   int                `json:"total_pages"`
	TotalResults int                `json:"total_results"`
	Results      []movieSummaryJSON `json:"results"`
}

type genreJSON struct {
	ID   int    `json:"id"`
	Name string `json:"name"`
}

type genresJSON struct {
	Genres []genreJSON `json:"genres"`
}

type castMemberJSON struct {
	Name       string `json:"name"`
	Character  string `json:"character"`
	ProfileURL string `json:"profile_url,omitempty"`
}

type movieDetailsJSON struct {
	movieSummaryJSON
	Genres     []genreJSON      `json:"genres"`
	Runtime    int              `json:"runtime"`
	Tagline    string           `json:"tagline"`
	Cast       []castMemberJSON `json:"cast"`
	TrailerKey string           `json:"trailer_key,omitempty"`
}

type imageURLs struct {
	base string
}

func (i imageURLs) build(size, path string) string {
	if path == "" {
		return ""
	}
	return i.base + "/" + size + path
}

func (i imageURLs) summary(m movie.Summary) movieSummaryJSON {
	genreIDs := m.GenreIDs
	if genreIDs == nil {
		genreIDs = []int{}
	}
	return movieSummaryJSON{
		ID:          m.ID,
		Title:       m.Title,
		Overview:    m.Overview,
		ReleaseDate: m.ReleaseDate,
		PosterURL:   i.build(posterSize, m.PosterPath),
		BackdropURL: i.build(backdropSize, m.BackdropPath),
		VoteAverage: m.VoteAverage,
		VoteCount:   m.VoteCount,
		GenreIDs:    genreIDs,
	}
}

func (i imageURLs) page(p movie.Page) pageJSON {
	results := make([]movieSummaryJSON, 0, len(p.Items))
	for _, item := range p.Items {
		results = append(results, i.summary(item))
	}
	return pageJSON{
		Page:         p.Page,
		TotalPages:   p.TotalPages,
		TotalResults: p.TotalResults,
		Results:      results,
	}
}

func toGenresJSON(genres []movie.Genre) []genreJSON {
	items := make([]genreJSON, 0, len(genres))
	for _, genre := range genres {
		items = append(items, genreJSON{ID: genre.ID, Name: genre.Name})
	}
	return items
}

func (i imageURLs) details(d movie.Details) movieDetailsJSON {
	cast := make([]castMemberJSON, 0, len(d.Cast))
	for _, member := range d.Cast {
		cast = append(cast, castMemberJSON{
			Name:       member.Name,
			Character:  member.Character,
			ProfileURL: i.build(profileSize, member.ProfilePath),
		})
	}
	return movieDetailsJSON{
		movieSummaryJSON: i.summary(d.Summary),
		Genres:           toGenresJSON(d.Genres),
		Runtime:          d.Runtime,
		Tagline:          d.Tagline,
		Cast:             cast,
		TrailerKey:       d.TrailerKey,
	}
}
