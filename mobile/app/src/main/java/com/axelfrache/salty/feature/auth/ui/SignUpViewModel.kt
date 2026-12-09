package com.axelfrache.salty.feature.auth.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.axelfrache.salty.core.auth.AuthRepository
import com.axelfrache.salty.core.auth.AuthResult
import com.axelfrache.salty.feature.auth.domain.AuthValidator
import com.axelfrache.salty.feature.auth.domain.Field
import com.axelfrache.salty.feature.auth.domain.FieldError
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SignUpUiState(
    val email: String = "",
    val password: String = "",
    val passwordConfirmation: String = "",
    val errors: Map<Field, FieldError> = emptyMap(),
    val formError: FormError? = null,
    val loading: Boolean = false,
)

@HiltViewModel
class SignUpViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SignUpUiState())
    val state: StateFlow<SignUpUiState> = _state.asStateFlow()

    fun onEmailChange(value: String) = edit(Field.Email) { copy(email = value) }

    fun onPasswordChange(value: String) = edit(Field.Password, Field.PasswordConfirmation) { copy(password = value) }

    fun onPasswordConfirmationChange(value: String) =
        edit(Field.PasswordConfirmation) { copy(passwordConfirmation = value) }

    /** Editing a field clears what was said about it, so an old error never sticks to new text. */
    private fun edit(vararg fields: Field, change: SignUpUiState.() -> SignUpUiState) = _state.update {
        it.change().copy(errors = it.errors - fields.toSet(), formError = null)
    }

    fun submit() {
        val current = _state.value
        if (current.loading) return

        val errors = AuthValidator.signUp(current.email, current.password, current.passwordConfirmation)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors, formError = null) }
            return
        }

        _state.update { it.copy(loading = true, errors = emptyMap(), formError = null) }
        viewModelScope.launch {
            val result = auth.register(current.email, current.password)
            val errors = if (result == AuthResult.EmailTaken) mapOf(Field.Email to FieldError.EmailTaken) else emptyMap()
            // On success the session is stored: the app swaps to the signed-in screens on its own.
            _state.update {
                it.copy(loading = false, errors = errors, formError = result.toFormError(FormError.InvalidSignUp))
            }
        }
    }
}
