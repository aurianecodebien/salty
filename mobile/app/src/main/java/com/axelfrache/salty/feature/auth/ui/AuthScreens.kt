package com.axelfrache.salty.feature.auth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.axelfrache.salty.R
import com.axelfrache.salty.feature.auth.domain.Field

@Composable
fun LoginScreen(
    onGoToSignUp: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    AuthForm(
        title = stringResource(R.string.auth_login_title),
        subtitle = stringResource(R.string.auth_login_subtitle),
        submitLabel = stringResource(R.string.action_login),
        switchLabel = stringResource(R.string.auth_go_to_signup),
        formError = state.formError,
        loading = state.loading,
        onSubmit = viewModel::submit,
        onSwitch = onGoToSignUp,
        modifier = modifier,
    ) {
        AuthTextField(
            value = state.email,
            onValueChange = viewModel::onEmailChange,
            label = stringResource(R.string.field_email),
            error = state.errors[Field.Email].message(),
            keyboardType = KeyboardType.Email,
            enabled = !state.loading,
        )
        AuthTextField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = stringResource(R.string.field_password),
            error = state.errors[Field.Password].message(),
            isPassword = true,
            imeAction = ImeAction.Done,
            onImeAction = viewModel::submit,
            enabled = !state.loading,
        )
    }
}

@Composable
fun SignUpScreen(
    onGoToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SignUpViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    AuthForm(
        title = stringResource(R.string.auth_signup_title),
        subtitle = stringResource(R.string.auth_signup_subtitle),
        submitLabel = stringResource(R.string.action_signup),
        switchLabel = stringResource(R.string.auth_go_to_login),
        formError = state.formError,
        loading = state.loading,
        onSubmit = viewModel::submit,
        onSwitch = onGoToLogin,
        modifier = modifier,
    ) {
        AuthTextField(
            value = state.email,
            onValueChange = viewModel::onEmailChange,
            label = stringResource(R.string.field_email),
            error = state.errors[Field.Email].message(),
            keyboardType = KeyboardType.Email,
            enabled = !state.loading,
        )
        AuthTextField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = stringResource(R.string.field_password),
            error = state.errors[Field.Password].message(),
            isPassword = true,
            enabled = !state.loading,
        )
        AuthTextField(
            value = state.passwordConfirmation,
            onValueChange = viewModel::onPasswordConfirmationChange,
            label = stringResource(R.string.field_password_confirmation),
            error = state.errors[Field.PasswordConfirmation].message(),
            isPassword = true,
            imeAction = ImeAction.Done,
            onImeAction = viewModel::submit,
            enabled = !state.loading,
        )
    }
}

@Composable
private fun AuthForm(
    title: String,
    subtitle: String,
    submitLabel: String,
    switchLabel: String,
    formError: FormError?,
    loading: Boolean,
    onSubmit: () -> Unit,
    onSwitch: () -> Unit,
    modifier: Modifier = Modifier,
    fields: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))

        fields()

        if (formError != null) {
            Text(
                text = stringResource(formError.messageRes),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Button(
            onClick = onSubmit,
            enabled = !loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text(submitLabel)
            }
        }

        TextButton(
            onClick = onSwitch,
            enabled = !loading,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) { Text(switchLabel) }
    }
}
