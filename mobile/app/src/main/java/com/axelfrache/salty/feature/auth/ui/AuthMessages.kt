package com.axelfrache.salty.feature.auth.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.axelfrache.salty.R
import com.axelfrache.salty.core.auth.AuthResult
import com.axelfrache.salty.feature.auth.domain.FieldError

@StringRes
fun FieldError.messageRes(): Int = when (this) {
    FieldError.Required -> R.string.error_required
    FieldError.EmailInvalid -> R.string.error_email_invalid
    FieldError.EmailTaken -> R.string.error_email_taken
    FieldError.PasswordTooShort -> R.string.error_password_too_short
    FieldError.PasswordTooLong -> R.string.error_password_too_long
    FieldError.PasswordMismatch -> R.string.error_password_mismatch
}

/** The text under a field, or null when the field has no error. */
@Composable
fun FieldError?.message(): String? = this?.let { stringResource(it.messageRes()) }

/** A problem with the whole form, shown above the button. */
enum class FormError(@StringRes val messageRes: Int) {
    InvalidCredentials(R.string.error_invalid_credentials),

    /** The API refused the values although the app's own checks passed. */
    InvalidLogin(R.string.error_invalid_login),
    InvalidSignUp(R.string.error_invalid_signup),
    NoConnection(R.string.error_no_connection),
    Generic(R.string.error_generic),
}

/**
 * What both forms say about an outcome that is not their own: [invalidInput] when the API refused
 * the values, the network and generic errors otherwise. Null for success and for the outcomes
 * each form handles itself (wrong credentials on login, a taken email on sign-up).
 */
fun AuthResult.toFormError(invalidInput: FormError): FormError? = when (this) {
    AuthResult.InvalidInput -> invalidInput
    AuthResult.NoConnection -> FormError.NoConnection
    AuthResult.Failed -> FormError.Generic
    AuthResult.Success, AuthResult.EmailTaken, AuthResult.InvalidCredentials -> null
}
