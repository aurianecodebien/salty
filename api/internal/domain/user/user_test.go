package user

import (
	"errors"
	"strings"
	"testing"
)

func TestNormalizeEmail(t *testing.T) {
	valid := map[string]string{
		"Axel@Example.com":      "axel@example.com",
		"  lea@mail.fr  ":       "lea@mail.fr",
		"first.last+tag@a.b.co": "first.last+tag@a.b.co",
	}
	for input, want := range valid {
		got, err := NormalizeEmail(input)
		if err != nil || got != want {
			t.Errorf("NormalizeEmail(%q) = %q, %v; want %q", input, got, err, want)
		}
	}

	invalid := []string{
		"",
		"   ",
		"not-an-email",
		"missing@tld",
		"@example.com",
		"Name <name@example.com>",
		"a@b@c.com",
		strings.Repeat("a", 250) + "@example.com",
	}
	for _, input := range invalid {
		if _, err := NormalizeEmail(input); !errors.Is(err, ErrInvalidEmail) {
			t.Errorf("NormalizeEmail(%q) error = %v, want ErrInvalidEmail", input, err)
		}
	}
}

func TestValidatePassword(t *testing.T) {
	for _, password := range []string{"12345678", strings.Repeat("a", 72)} {
		if err := ValidatePassword(password); err != nil {
			t.Errorf("ValidatePassword(%d chars) = %v", len(password), err)
		}
	}
	for _, password := range []string{"", "short", strings.Repeat("a", 73)} {
		if err := ValidatePassword(password); !errors.Is(err, ErrWeakPassword) {
			t.Errorf("ValidatePassword(%d chars) = %v, want ErrWeakPassword", len(password), err)
		}
	}
}
