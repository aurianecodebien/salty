package com.axelfrache.salty.feature.profile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.axelfrache.salty.core.auth.AuthRepository
import com.axelfrache.salty.core.auth.SessionCheck
import com.axelfrache.salty.core.model.AuthUser
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    /** The stored profile: shown at once, even offline. */
    val user: StateFlow<AuthUser?> =
        auth.user.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), auth.currentUser)

    private val _check = MutableStateFlow<SessionCheck?>(null)

    /** What the API said about the session, like the "Session" line of the web account page. Null while checking. */
    val check: StateFlow<SessionCheck?> = _check.asStateFlow()

    init {
        viewModelScope.launch { _check.value = auth.checkSession() }
    }

    fun logout() = auth.logout()
}
