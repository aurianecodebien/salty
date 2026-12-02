package account

import (
	"context"
	"errors"
	"fmt"

	"salty/api/internal/app/port"
	"salty/api/internal/domain/user"
)

const timingPassword = "salty-timing-equalizer"

type Session struct {
	Token port.Token
	User  user.User
}

type Service struct {
	users      port.UserRepository
	hasher     port.PasswordHasher
	issuer     port.TokenIssuer
	timingHash string
}

func NewService(users port.UserRepository, hasher port.PasswordHasher, issuer port.TokenIssuer) (*Service, error) {
	timingHash, err := hasher.Hash(timingPassword)
	if err != nil {
		return nil, fmt.Errorf("prepare password hasher: %w", err)
	}
	return &Service{users: users, hasher: hasher, issuer: issuer, timingHash: timingHash}, nil
}

func (s *Service) Register(ctx context.Context, rawEmail, password string) (Session, error) {
	email, err := user.NormalizeEmail(rawEmail)
	if err != nil {
		return Session{}, err
	}
	if err := user.ValidatePassword(password); err != nil {
		return Session{}, err
	}

	hash, err := s.hasher.Hash(password)
	if err != nil {
		return Session{}, fmt.Errorf("hash password: %w", err)
	}

	created, err := s.users.Create(ctx, email, hash)
	if err != nil {
		return Session{}, err
	}
	return s.session(created)
}

func (s *Service) Login(ctx context.Context, rawEmail, password string) (Session, error) {
	email, err := user.NormalizeEmail(rawEmail)
	if err != nil {
		_ = s.hasher.Compare(s.timingHash, password)
		return Session{}, user.ErrInvalidCredentials
	}

	found, hash, err := s.users.FindCredentialsByEmail(ctx, email)
	if errors.Is(err, user.ErrNotFound) {
		_ = s.hasher.Compare(s.timingHash, password)
		return Session{}, user.ErrInvalidCredentials
	}
	if err != nil {
		return Session{}, err
	}

	if hash == "" {
		_ = s.hasher.Compare(s.timingHash, password)
		return Session{}, user.ErrInvalidCredentials
	}
	if err := s.hasher.Compare(hash, password); err != nil {
		return Session{}, user.ErrInvalidCredentials
	}
	return s.session(found)
}

func (s *Service) Profile(ctx context.Context, identity user.Identity) (user.User, error) {
	email, err := user.NormalizeEmail(identity.Email)
	if err != nil {
		return user.User{}, user.ErrInvalidToken
	}
	return s.users.Upsert(ctx, identity.UserID, email)
}

func (s *Service) session(u user.User) (Session, error) {
	token, err := s.issuer.Issue(u)
	if err != nil {
		return Session{}, fmt.Errorf("issue token: %w", err)
	}
	return Session{Token: token, User: u}, nil
}
