package tmdb

import "salty/api/internal/domain/movie"

type movieDTO struct {
	ID           int     `json:"id"`
	Title        string  `json:"title"`
	Overview     string  `json:"overview"`
	ReleaseDate  string  `json:"release_date"`
	PosterPath   string  `json:"poster_path"`
	BackdropPath string  `json:"backdrop_path"`
	VoteAverage  float64 `json:"vote_average"`
	VoteCount    int     `json:"vote_count"`
	GenreIDs     []int   `json:"genre_ids"`
}

type pageDTO struct {
	Page         int        `json:"page"`
	Results      []movieDTO `json:"results"`
	TotalPages   int        `json:"total_pages"`
	TotalResults int        `json:"total_results"`
}

type genreDTO struct {
	ID   int    `json:"id"`
	Name string `json:"name"`
}

type genresDTO struct {
	Genres []genreDTO `json:"genres"`
}

type castDTO struct {
	Name        string `json:"name"`
	Character   string `json:"character"`
	ProfilePath string `json:"profile_path"`
}

type videoDTO struct {
	Key      string `json:"key"`
	Site     string `json:"site"`
	Type     string `json:"type"`
	Official bool   `json:"official"`
}

type detailsDTO struct {
	movieDTO
	Genres  []genreDTO `json:"genres"`
	Runtime int        `json:"runtime"`
	Tagline string     `json:"tagline"`
	Credits struct {
		Cast []castDTO `json:"cast"`
	} `json:"credits"`
	Videos struct {
		Results []videoDTO `json:"results"`
	} `json:"videos"`
}

const maxCast = 10

func (d movieDTO) toSummary() movie.Summary {
	genreIDs := d.GenreIDs
	if genreIDs == nil {
		genreIDs = []int{}
	}
	return movie.Summary{
		ID:           d.ID,
		Title:        d.Title,
		Overview:     d.Overview,
		ReleaseDate:  d.ReleaseDate,
		PosterPath:   d.PosterPath,
		BackdropPath: d.BackdropPath,
		VoteAverage:  d.VoteAverage,
		VoteCount:    d.VoteCount,
		GenreIDs:     genreIDs,
	}
}

func (d pageDTO) toDomain() movie.Page {
	items := make([]movie.Summary, 0, len(d.Results))
	for _, result := range d.Results {
		items = append(items, result.toSummary())
	}
	return movie.Page{
		Items:        items,
		Page:         d.Page,
		TotalPages:   d.TotalPages,
		TotalResults: d.TotalResults,
	}
}

func (d genresDTO) toDomain() []movie.Genre {
	genres := make([]movie.Genre, 0, len(d.Genres))
	for _, genre := range d.Genres {
		genres = append(genres, movie.Genre{ID: genre.ID, Name: genre.Name})
	}
	return genres
}

func (d detailsDTO) toDomain() movie.Details {
	summary := d.movieDTO.toSummary()

	genres := make([]movie.Genre, 0, len(d.Genres))
	summary.GenreIDs = make([]int, 0, len(d.Genres))
	for _, genre := range d.Genres {
		genres = append(genres, movie.Genre{ID: genre.ID, Name: genre.Name})
		summary.GenreIDs = append(summary.GenreIDs, genre.ID)
	}

	cast := make([]movie.CastMember, 0, maxCast)
	for _, member := range d.Credits.Cast {
		if len(cast) == maxCast {
			break
		}
		cast = append(cast, movie.CastMember{
			Name:        member.Name,
			Character:   member.Character,
			ProfilePath: member.ProfilePath,
		})
	}

	return movie.Details{
		Summary:    summary,
		Genres:     genres,
		Runtime:    d.Runtime,
		Tagline:    d.Tagline,
		Cast:       cast,
		TrailerKey: pickTrailer(d.Videos.Results),
	}
}

func pickTrailer(videos []videoDTO) string {
	fallback := ""
	for _, video := range videos {
		if video.Site != "YouTube" || video.Type != "Trailer" {
			continue
		}
		if video.Official {
			return video.Key
		}
		if fallback == "" {
			fallback = video.Key
		}
	}
	return fallback
}
