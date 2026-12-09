package com.axelfrache.salty.feature.auth.domain

enum class Field { Email, Password, PasswordConfirmation }

/** Why a field is refused. */
enum class FieldError {
    Required,
    EmailInvalid,
    EmailTaken,
    PasswordTooShort,
    PasswordTooLong,
    PasswordMismatch,
}

/**
 * Same rules as the API (api/internal/domain/user): the server stays the judge,
 * these checks only save a round trip.
 */
object AuthValidator {
    private const val MIN_PASSWORD = 8
    private const val MAX_PASSWORD = 72

    private val emailPattern = Regex("^[^@\\s<>]+@[^@\\s<>]+\\.[^@\\s<>.]+$")

    fun email(value: String): FieldError? {
        val v = value.trim()
        return when {
            v.isEmpty() -> FieldError.Required
            !emailPattern.matches(v) -> FieldError.EmailInvalid
            else -> null
        }
    }

    /** The API counts bytes (bcrypt reads at most 72), so a password is measured in bytes too. */
    fun newPassword(value: String): FieldError? {
        val bytes = value.toByteArray(Charsets.UTF_8).size
        return when {
            value.isEmpty() -> FieldError.Required
            bytes < MIN_PASSWORD -> FieldError.PasswordTooShort
            bytes > MAX_PASSWORD -> FieldError.PasswordTooLong
            else -> null
        }
    }

    fun confirmation(password: String, confirmation: String): FieldError? = when {
        confirmation.isEmpty() -> FieldError.Required
        confirmation != password -> FieldError.PasswordMismatch
        else -> null
    }

    /** Login only needs something to send: the server knows the real rules for an existing account. */
    fun required(value: String): FieldError? = if (value.isBlank()) FieldError.Required else null

    fun signUp(email: String, password: String, confirmation: String): Map<Field, FieldError> = buildMap {
        email(email)?.let { put(Field.Email, it) }
        newPassword(password)?.let { put(Field.Password, it) }
        confirmation(password, confirmation)?.let { put(Field.PasswordConfirmation, it) }
    }

    fun login(email: String, password: String): Map<Field, FieldError> = buildMap {
        required(email)?.let { put(Field.Email, it) }
        required(password)?.let { put(Field.Password, it) }
    }
}
