package com.axelfrache.salty.feature.auth.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidatorTest {

    @Test
    fun `a valid sign-up has no error`() {
        assertEquals(emptyMap<Field, FieldError>(), AuthValidator.signUp("alice@example.com", "password1", "password1"))
    }

    @Test
    fun `email rules`() {
        assertEquals(FieldError.Required, AuthValidator.email(""))
        assertEquals(FieldError.EmailInvalid, AuthValidator.email("alice"))
        assertEquals(FieldError.EmailInvalid, AuthValidator.email("alice@example"))
        assertEquals(FieldError.EmailInvalid, AuthValidator.email("alice @example.com"))
        assertNull(AuthValidator.email(" alice@example.com "))
    }

    @Test
    fun `password length is counted in bytes like the api does`() {
        assertEquals(FieldError.Required, AuthValidator.newPassword(""))
        assertEquals(FieldError.PasswordTooShort, AuthValidator.newPassword("1234567"))
        assertNull(AuthValidator.newPassword("12345678"))
        assertNull(AuthValidator.newPassword("a".repeat(72)))
        assertEquals(FieldError.PasswordTooLong, AuthValidator.newPassword("a".repeat(73)))
        // 4 two-byte characters = 8 bytes: long enough for the API.
        assertNull(AuthValidator.newPassword("é".repeat(4)))
        // 40 two-byte characters = 80 bytes: too long for bcrypt even though short in characters.
        assertEquals(FieldError.PasswordTooLong, AuthValidator.newPassword("é".repeat(40)))
    }

    @Test
    fun `confirmation must be filled and identical`() {
        assertEquals(FieldError.Required, AuthValidator.confirmation("password1", ""))
        assertEquals(FieldError.PasswordMismatch, AuthValidator.confirmation("password1", "password2"))
        assertEquals(FieldError.PasswordMismatch, AuthValidator.confirmation("password1", "Password1"))
        assertNull(AuthValidator.confirmation("password1", "password1"))
    }

    @Test
    fun `login only asks for something to send`() {
        assertEquals(
            mapOf(Field.Email to FieldError.Required, Field.Password to FieldError.Required),
            AuthValidator.login(" ", ""),
        )
        assertEquals(emptyMap<Field, FieldError>(), AuthValidator.login("a", "b"))
    }
}
