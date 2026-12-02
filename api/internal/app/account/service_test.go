package account

import (
	"context"
	"errors"
	"strings"
	"testing"
	"time"

	"salty/api/internal/app/port"
	"salty/api/internal/domain/user"
)

type fakeUsers struct {
	byEmail map[string]user.User
	hashes  map[string]string
	nextID  int
}

func newFakeUsers() *fakeUsers {
	return &fakeUsers{byEmail: map[string]user.User{}, hashes: map[string]string{}}
}

func (f *fakeUsers) Create(_ context.Context, email, hash string) (user.User, error) {
	if _, exists := f.byEmail[email]; exists {
		return user.User{}, user.ErrEmailTaken
	}
	f.nextID++
	created := user.User{ID: "user-" + string(rune('0'+f.nextID)), Email: email, CreatedAt: time.Now()}
	f.byEmail[email] = created
	f.hashes[email] = hash
	return created, nil
}

func (f *fakeUsers) FindCredentialsByEmail(_ context.Context, email string) (user.User, string, error) {
	found, ok := f.byEmail[email]
	if !ok {
		return user.User{}, "", user.ErrNotFound
	}
	return found, f.hashes[email], nil
}

func (f *fakeUsers) Upsert(_ context.Context, id, email string) (user.User, error) {
	found := user.User{ID: id, Email: email}
	f.byEmail[email] = found
	return found, nil
}

type fakeHasher struct{}

func (fakeHasher) Hash(password string) (string, error) { return "hash:" + password, nil }

func (fakeHasher) Compare(hash, password string) error {
	if hash != "hash:"+password {
		return errors.New("mismatch")
	}
	return nil
}

type fakeIssuer struct{}

func (fakeIssuer) Issue(u user.User) (port.Token, error) {
	return port.Token{Value: "token-for-" + u.ID, ExpiresAt: time.Now().Add(time.Hour)}, nil
}

func newTestService(t *testing.T) (*Service, *fakeUsers) {
	t.Helper()
	users := newFakeUsers()
	service, err := NewService(users, fakeHasher{}, fakeIssuer{})
	if err != nil {
		t.Fatal(err)
	}
	return service, users
}

func TestRegisterNormalizesEmailAndIssuesToken(t *testing.T) {
	service, users := newTestService(t)

	session, err := service.Register(context.Background(), "  Axel@Example.COM ", "correct-horse")
	if err != nil {
		t.Fatal(err)
	}
	if session.User.Email != "axel@example.com" {
		t.Errorf("email = %q", session.User.Email)
	}
	if !strings.HasPrefix(session.Token.Value, "token-for-") {
		t.Errorf("token = %q", session.Token.Value)
	}
	if users.hashes["axel@example.com"] != "hash:correct-horse" {
		t.Error("password was not stored hashed")
	}
}

func TestRegisterValidation(t *testing.T) {
	service, _ := newTestService(t)

	if _, err := service.Register(context.Background(), "nope", "correct-horse"); !errors.Is(err, user.ErrInvalidEmail) {
		t.Errorf("err = %v, want ErrInvalidEmail", err)
	}
	if _, err := service.Register(context.Background(), "a@b.co", "short"); !errors.Is(err, user.ErrWeakPassword) {
		t.Errorf("err = %v, want ErrWeakPassword", err)
	}
}

func TestRegisterDuplicateEmail(t *testing.T) {
	service, _ := newTestService(t)

	if _, err := service.Register(context.Background(), "a@b.co", "correct-horse"); err != nil {
		t.Fatal(err)
	}
	if _, err := service.Register(context.Background(), "A@B.co", "another-pass"); !errors.Is(err, user.ErrEmailTaken) {
		t.Errorf("err = %v, want ErrEmailTaken", err)
	}
}

func TestLogin(t *testing.T) {
	service, _ := newTestService(t)
	if _, err := service.Register(context.Background(), "a@b.co", "correct-horse"); err != nil {
		t.Fatal(err)
	}

	session, err := service.Login(context.Background(), "A@b.co", "correct-horse")
	if err != nil {
		t.Fatal(err)
	}
	if session.User.Email != "a@b.co" || session.Token.Value == "" {
		t.Errorf("unexpected session: %+v", session)
	}
}

func TestLoginFailuresAreIndistinguishable(t *testing.T) {
	service, users := newTestService(t)
	if _, err := service.Register(context.Background(), "a@b.co", "correct-horse"); err != nil {
		t.Fatal(err)
	}
	users.byEmail["sso@b.co"] = user.User{ID: "sso", Email: "sso@b.co"}

	cases := map[string][2]string{
		"wrong password":  {"a@b.co", "wrong-password"},
		"unknown email":   {"ghost@b.co", "correct-horse"},
		"invalid email":   {"nope", "correct-horse"},
		"no local secret": {"sso@b.co", "correct-horse"},
	}
	for name, credentials := range cases {
		t.Run(name, func(t *testing.T) {
			_, err := service.Login(context.Background(), credentials[0], credentials[1])
			if !errors.Is(err, user.ErrInvalidCredentials) {
				t.Fatalf("err = %v, want ErrInvalidCredentials", err)
			}
		})
	}
}

func TestProfileUpsertsIdentity(t *testing.T) {
	service, users := newTestService(t)

	profile, err := service.Profile(context.Background(), user.Identity{UserID: "kc-1", Email: "Lea@Mail.fr"})
	if err != nil {
		t.Fatal(err)
	}
	if profile.ID != "kc-1" || profile.Email != "lea@mail.fr" {
		t.Errorf("profile = %+v", profile)
	}
	if _, ok := users.byEmail["lea@mail.fr"]; !ok {
		t.Error("identity was not stored")
	}

	if _, err := service.Profile(context.Background(), user.Identity{UserID: "kc-2", Email: ""}); !errors.Is(err, user.ErrInvalidToken) {
		t.Errorf("err = %v, want ErrInvalidToken", err)
	}
}
