package com.axelfrache.salty.feature.auth

import com.axelfrache.salty.core.auth.AuthRepository
import com.axelfrache.salty.core.auth.AuthResult
import com.axelfrache.salty.feature.auth.domain.Field
import com.axelfrache.salty.feature.auth.domain.FieldError
import com.axelfrache.salty.core.auth.SessionCheck
import com.axelfrache.salty.core.model.AuthUser
import com.axelfrache.salty.feature.auth.ui.FormError
import com.axelfrache.salty.feature.auth.ui.LoginViewModel
import com.axelfrache.salty.feature.auth.ui.SignUpViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

private class FakeAuthRepository(var result: AuthResult = AuthResult.Success) : AuthRepository {
    override val user: Flow<AuthUser?> = emptyFlow()
    override val currentUser: AuthUser? = null
    var registerCalls = 0
    var loginCalls = 0
    var lastRegister: Pair<String, String>? = null

    override suspend fun register(email: String, password: String): AuthResult {
        registerCalls++
        lastRegister = email to password
        return result
    }

    override suspend fun login(email: String, password: String): AuthResult {
        loginCalls++
        return result
    }

    override suspend fun checkSession() = SessionCheck.Active
    override fun logout() = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelsTest {

    private val repo = FakeAuthRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun SignUpViewModel.fill(password: String = "password1", confirmation: String = "password1") {
        onEmailChange("alice@example.com")
        onPasswordChange(password)
        onPasswordConfirmationChange(confirmation)
    }

    @Test
    fun `sign-up refuses mismatching passwords without calling the api`() {
        val vm = SignUpViewModel(repo).apply { fill(confirmation = "password2") }

        vm.submit()

        assertEquals(mapOf(Field.PasswordConfirmation to FieldError.PasswordMismatch), vm.state.value.errors)
        assertEquals(0, repo.registerCalls)
    }

    @Test
    fun `sign-up shows every empty field at once`() {
        val vm = SignUpViewModel(repo)
        vm.submit()
        assertEquals(setOf(Field.Email, Field.Password, Field.PasswordConfirmation), vm.state.value.errors.keys)
    }

    @Test
    fun `sign-up sends the form and ends loading on success`() {
        val vm = SignUpViewModel(repo).apply { fill() }

        vm.submit()

        assertEquals("alice@example.com" to "password1", repo.lastRegister)
        assertFalse(vm.state.value.loading)
        assertEquals(emptyMap<Field, FieldError>(), vm.state.value.errors)
    }

    @Test
    fun `sign-up shows a taken email under the email field`() {
        repo.result = AuthResult.EmailTaken
        val vm = SignUpViewModel(repo).apply { fill() }

        vm.submit()

        assertEquals(mapOf(Field.Email to FieldError.EmailTaken), vm.state.value.errors)
    }

    @Test
    fun `sign-up shows a form error when the api refuses the input`() {
        repo.result = AuthResult.InvalidInput
        val vm = SignUpViewModel(repo).apply { fill() }

        vm.submit()

        assertEquals(FormError.InvalidSignUp, vm.state.value.formError)
    }

    @Test
    fun `editing a field clears its error only`() {
        val vm = SignUpViewModel(repo)
        vm.submit()

        vm.onEmailChange("alice@example.com")

        assertEquals(setOf(Field.Password, Field.PasswordConfirmation), vm.state.value.errors.keys)
    }

    @Test
    fun `changing the password clears a stale mismatch`() {
        val vm = SignUpViewModel(repo).apply { fill(confirmation = "password2") }
        vm.submit()

        vm.onPasswordChange("password2")

        assertNull(vm.state.value.errors[Field.PasswordConfirmation])
    }

    @Test
    fun `sign-up reports a missing connection`() {
        repo.result = AuthResult.NoConnection
        val vm = SignUpViewModel(repo).apply { fill() }

        vm.submit()

        assertEquals(FormError.NoConnection, vm.state.value.formError)
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun `login needs both fields`() {
        val vm = LoginViewModel(repo)
        vm.submit()
        assertEquals(setOf(Field.Email, Field.Password), vm.state.value.errors.keys)
        assertEquals(0, repo.loginCalls)
    }

    @Test
    fun `login reports wrong credentials as a form error`() {
        repo.result = AuthResult.InvalidCredentials
        val vm = LoginViewModel(repo)
        vm.onEmailChange("alice@example.com")
        vm.onPasswordChange("nope")

        vm.submit()

        assertEquals(FormError.InvalidCredentials, vm.state.value.formError)
        assertEquals(1, repo.loginCalls)
    }

    @Test
    fun `typing after an error removes it`() {
        repo.result = AuthResult.InvalidCredentials
        val vm = LoginViewModel(repo)
        vm.onEmailChange("a@b.co")
        vm.onPasswordChange("x")
        vm.submit()

        vm.onPasswordChange("xy")

        assertNull(vm.state.value.formError)
    }
}
