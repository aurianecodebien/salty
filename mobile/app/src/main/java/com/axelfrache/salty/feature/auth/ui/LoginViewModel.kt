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

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val errors: Map<Field, FieldError> = emptyMap(),
    val formError: FormError? = null,
    val loading: Boolean = false,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onEmailChange(value: String) = edit(Field.Email) { copy(email = value) }

    fun onPasswordChange(value: String) = edit(Field.Password) { copy(password = value) }

    /** Editing a field clears what was said about it, so an old error never sticks to new text. */
    private fun edit(field: Field, change: LoginUiState.() -> LoginUiState) = _state.update {
        it.change().copy(errors = it.errors - field, formError = null)
    }

    fun submit() {
        val current = _state.value
        if (current.loading) return

        val errors = AuthValidator.login(current.email, current.password)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors, formError = null) }
            return
        }

        _state.update { it.copy(loading = true, errors = emptyMap(), formError = null) }
        viewModelScope.launch {
            val result = auth.login(current.email, current.password)
            val formError = if (result == AuthResult.InvalidCredentials) {
                FormError.InvalidCredentials
            } else {
                result.toFormError(FormError.InvalidLogin)
            }
            // On success the session is stored: the app swaps to the signed-in screens on its own.
            _state.update { it.copy(loading = false, formError = formError) }
        }
    }
}
