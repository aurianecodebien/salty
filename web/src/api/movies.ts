import { apiRequest } from './client.ts'

// Mirrors api/internal/adapter/inbound/http/catalogue_dto.go.
export type MovieSummary = {
  id: number
  title: string
  overview: string
  release_date: string
  poster_url?: string
  backdrop_url?: string
  vote_average: number
  vote_count: number
  genre_ids: number[]
}

export type MoviePage = {
  page: number
  total_pages: number
  total_results: number
  results: MovieSummary[]
}

export type Genre = { id: number; name: string }

export type CastMember = {
  name: string
  character: string
  profile_url?: string
}

export type MovieDetails = MovieSummary & {
  genres: Genre[]
  runtime: number
  tagline: string
  cast: CastMember[]
  trailer_key?: string
}

export type TrendingWindow = 'day' | 'week'

export type MovieFilter = {
  query?: string
  genre?: number
  year?: number
  minRating?: number
  page?: number
}

type CatalogueOptions = { language?: string; signal?: AbortSignal }

export function fetchTrending(
  { window = 'day', page = 1, language, signal }: CatalogueOptions & { window?: TrendingWindow; page?: number } = {},
): Promise<MoviePage> {
  return apiRequest<MoviePage>('/v1/movies/trending', { query: { window, page, language }, signal })
}

export function fetchPopular(
  { page = 1, language, signal }: CatalogueOptions & { page?: number } = {},
): Promise<MoviePage> {
  return apiRequest<MoviePage>('/v1/movies/popular', { query: { page, language }, signal })
}

export function searchMovies(filter: MovieFilter, { language, signal }: CatalogueOptions = {}): Promise<MoviePage> {
  return apiRequest<MoviePage>('/v1/movies', {
    query: {
      query: filter.query?.trim(),
      genre: filter.genre,
      year: filter.year,
      min_rating: filter.minRating,
      page: filter.page ?? 1,
      language,
    },
    signal,
  })
}

export function fetchMovie(id: number, { language, signal }: CatalogueOptions = {}): Promise<MovieDetails> {
  return apiRequest<MovieDetails>(`/v1/movies/${id}`, { query: { language }, signal })
}

export async function fetchGenres({ language, signal }: CatalogueOptions = {}): Promise<Genre[]> {
  const body = await apiRequest<{ genres: Genre[] }>('/v1/genres', { query: { language }, signal })
  return body.genres
}
