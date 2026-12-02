package tmdb

import (
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"strconv"
	"strings"
	"time"

	"salty/api/internal/domain/movie"
)

const minVotesForRating = 50

type Client struct {
	baseURL    string
	token      string
	http       *http.Client
	maxRetries int
	retryDelay time.Duration
}

func NewClient(baseURL, token string, httpClient *http.Client) *Client {
	return &Client{
		baseURL:    strings.TrimRight(baseURL, "/"),
		token:      token,
		http:       httpClient,
		maxRetries: 2,
		retryDelay: 300 * time.Millisecond,
	}
}

func (c *Client) Trending(ctx context.Context, language, window string, page int) (movie.Page, error) {
	var dto pageDTO
	if err := c.get(ctx, "/trending/movie/"+window, listParams(language, page), &dto); err != nil {
		return movie.Page{}, err
	}
	return dto.toDomain(), nil
}

func (c *Client) Popular(ctx context.Context, language string, page int) (movie.Page, error) {
	var dto pageDTO
	if err := c.get(ctx, "/movie/popular", listParams(language, page), &dto); err != nil {
		return movie.Page{}, err
	}
	return dto.toDomain(), nil
}

func (c *Client) Search(ctx context.Context, language string, filter movie.Filter) (movie.Page, error) {
	params := listParams(language, filter.Page)
	params.Set("query", filter.Query)
	params.Set("include_adult", "false")
	if filter.Year > 0 {
		params.Set("year", strconv.Itoa(filter.Year))
	}

	var dto pageDTO
	if err := c.get(ctx, "/search/movie", params, &dto); err != nil {
		return movie.Page{}, err
	}
	return dto.toDomain(), nil
}

func (c *Client) Discover(ctx context.Context, language string, filter movie.Filter) (movie.Page, error) {
	params := listParams(language, filter.Page)
	params.Set("sort_by", "popularity.desc")
	params.Set("include_adult", "false")
	if filter.GenreID > 0 {
		params.Set("with_genres", strconv.Itoa(filter.GenreID))
	}
	if filter.Year > 0 {
		params.Set("primary_release_year", strconv.Itoa(filter.Year))
	}
	if filter.MinRating > 0 {
		params.Set("vote_average.gte", strconv.FormatFloat(filter.MinRating, 'f', 1, 64))
		params.Set("vote_count.gte", strconv.Itoa(minVotesForRating))
	}

	var dto pageDTO
	if err := c.get(ctx, "/discover/movie", params, &dto); err != nil {
		return movie.Page{}, err
	}
	return dto.toDomain(), nil
}

func (c *Client) Details(ctx context.Context, language string, id int) (movie.Details, error) {
	params := url.Values{}
	params.Set("language", language)
	params.Set("append_to_response", "credits,videos")
	params.Set("include_video_language", videoLanguages(language))

	var dto detailsDTO
	if err := c.get(ctx, "/movie/"+strconv.Itoa(id), params, &dto); err != nil {
		return movie.Details{}, err
	}
	return dto.toDomain(), nil
}

func (c *Client) Genres(ctx context.Context, language string) ([]movie.Genre, error) {
	params := url.Values{}
	params.Set("language", language)

	var dto genresDTO
	if err := c.get(ctx, "/genre/movie/list", params, &dto); err != nil {
		return nil, err
	}
	return dto.toDomain(), nil
}

func listParams(language string, page int) url.Values {
	params := url.Values{}
	params.Set("language", language)
	params.Set("page", strconv.Itoa(page))
	return params
}

func videoLanguages(language string) string {
	prefix, _, _ := strings.Cut(language, "-")
	if prefix == "en" {
		return "en,null"
	}
	return prefix + ",en,null"
}

func (c *Client) get(ctx context.Context, path string, params url.Values, out any) error {
	endpoint := c.baseURL + path
	if len(params) > 0 {
		endpoint += "?" + params.Encode()
	}

	var lastErr error
	for attempt := 0; attempt <= c.maxRetries; attempt++ {
		if attempt > 0 {
			if err := sleep(ctx, c.retryDelay*time.Duration(attempt)); err != nil {
				return err
			}
		}

		retry, err := c.do(ctx, endpoint, out)
		if err == nil {
			return nil
		}
		lastErr = err
		if !retry {
			return err
		}
	}
	return lastErr
}

func (c *Client) do(ctx context.Context, endpoint string, out any) (bool, error) {
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, endpoint, nil)
	if err != nil {
		return false, fmt.Errorf("%w: build request: %v", movie.ErrUnavailable, err)
	}
	req.Header.Set("Authorization", "Bearer "+c.token)
	req.Header.Set("Accept", "application/json")

	resp, err := c.http.Do(req)
	if err != nil {
		if ctx.Err() != nil {
			return false, ctx.Err()
		}
		return true, fmt.Errorf("%w: %v", movie.ErrUnavailable, err)
	}
	defer resp.Body.Close()

	switch {
	case resp.StatusCode == http.StatusOK:
		if err := json.NewDecoder(resp.Body).Decode(out); err != nil {
			return false, fmt.Errorf("%w: decode response: %v", movie.ErrUnavailable, err)
		}
		return false, nil
	case resp.StatusCode == http.StatusNotFound:
		return false, movie.ErrNotFound
	case resp.StatusCode == http.StatusTooManyRequests:
		_, _ = io.Copy(io.Discard, io.LimitReader(resp.Body, 1<<16))
		return true, movie.ErrRateLimited
	case resp.StatusCode == http.StatusUnauthorized || resp.StatusCode == http.StatusForbidden:
		return false, fmt.Errorf("%w: tmdb rejected the credentials (status %d)", movie.ErrUnavailable, resp.StatusCode)
	case resp.StatusCode >= http.StatusInternalServerError:
		_, _ = io.Copy(io.Discard, io.LimitReader(resp.Body, 1<<16))
		return true, fmt.Errorf("%w: tmdb status %d", movie.ErrUnavailable, resp.StatusCode)
	default:
		return false, fmt.Errorf("%w: unexpected tmdb status %d", movie.ErrUnavailable, resp.StatusCode)
	}
}

func sleep(ctx context.Context, d time.Duration) error {
	timer := time.NewTimer(d)
	defer timer.Stop()

	select {
	case <-ctx.Done():
		return ctx.Err()
	case <-timer.C:
		return nil
	}
}
