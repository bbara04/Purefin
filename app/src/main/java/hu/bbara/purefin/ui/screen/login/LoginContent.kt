package hu.bbara.purefin.ui.screen.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.R
import hu.bbara.purefin.core.ui.R as CoreUiR
import hu.bbara.purefin.ui.common.button.PurefinTextButton
import hu.bbara.purefin.ui.common.image.PurefinLogo
import hu.bbara.purefin.ui.common.textfield.PurefinComplexTextField
import hu.bbara.purefin.ui.common.textfield.PurefinPasswordField
import hu.bbara.purefin.ui.screen.waiting.PurefinWaitingScreen

@Composable
fun LoginContent(
    state: LoginContentState,
    callbacks: LoginContentCallbacks,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme

    if (state.isLoggingIn) {
        PurefinWaitingScreen(modifier = modifier)
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag(LoginContentTag)
            .background(scheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PurefinLogo(
                color = scheme.primary,
                modifier = Modifier.size(64.dp)
            )

            Text(
                text = stringResource(R.string.app_name),
                color = scheme.onBackground,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                text = stringResource(R.string.login_tagline),
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(28.dp))

            when (state.phase) {
                LoginContentPhase.ServerSearch -> ServerSearchContent(state, callbacks)
                LoginContentPhase.Login -> LoginPhaseContent(state, callbacks)
            }
        }
    }
}

@Composable
private fun ServerSearchContent(
    state: LoginContentState,
    callbacks: LoginContentCallbacks
) {
    val scheme = MaterialTheme.colorScheme

    Text(
        text = stringResource(R.string.login_find_server_title),
        color = scheme.onBackground,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        text = stringResource(R.string.login_find_server_message),
        color = scheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 2.dp, bottom = 16.dp).fillMaxWidth()
    )

    Column(modifier = Modifier.testTag(LoginServerUrlFieldTag)) {
        PurefinComplexTextField(
            label = stringResource(R.string.login_server_url_label),
            value = state.serverUrl,
            onValueChange = callbacks.onServerUrlChange,
            placeholder = "http://192.168.1.100:8096",
            leadingIcon = Icons.Default.Storage,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Go
            ),
            keyboardActions = KeyboardActions(
                onGo = { if (!state.isSearching && state.serverUrl.isNotBlank()) callbacks.onFindServer() }
            ),
            isError = state.errorMessage != null,
            supportingText = state.errorMessage?.let { { ErrorText(it) } }
                ?: if (state.serverUrl.startsWith("http://", ignoreCase = true)) {
                    { Text(stringResource(CoreUiR.string.login_http_warning)) }
                } else null
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    PurefinTextButton(
        content = { Text(if (state.isSearching) stringResource(R.string.login_searching_server_button) else stringResource(R.string.login_find_server_button)) },
        onClick = callbacks.onFindServer,
        enabled = !state.isSearching && state.serverUrl.isNotBlank(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(LoginFindServerButtonTag)
            .height(48.dp)
    )

    if (state.discoveredServers.isNotEmpty()) {
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.login_nearby_servers_title),
            color = scheme.onBackground,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        state.discoveredServers.forEachIndexed { index, server ->
            TextButton(
                onClick = { callbacks.onDiscoveredServerClick(server) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("$LoginDiscoveredServerTagPrefix$index")
            ) {
                Text(
                    text = server.name?.let { "$it\n${server.address}" } ?: server.address,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun LoginPhaseContent(
    state: LoginContentState,
    callbacks: LoginContentCallbacks
) {
    val scheme = MaterialTheme.colorScheme
    val selectedServer = state.selectedServerName ?: state.selectedServerUrl.orEmpty()
    val focusManager = LocalFocusManager.current

    Text(
        text = stringResource(R.string.login_log_in_button),
        color = scheme.onBackground,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        text = selectedServer,
        color = scheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 2.dp).fillMaxWidth()
    )
    TextButton(
        onClick = callbacks.onChangeServer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(LoginChangeServerButtonTag)
    ) {
        Text(stringResource(R.string.login_change_server_button))
    }

    if (state.quickConnectAvailable) {
        Spacer(modifier = Modifier.height(8.dp))
        state.quickConnectCode?.let { code ->
            Text(
                text = code,
                color = scheme.primary,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(LoginQuickConnectCodeTag)
            )
            Text(
                text = stringResource(R.string.login_quick_connect_approve_message),
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(
                onClick = callbacks.onCancelQuickConnect,
                modifier = Modifier.testTag(LoginQuickConnectCancelButtonTag)
            ) {
                Text(stringResource(R.string.login_cancel_quick_connect_button))
            }
        } ?: FilledTonalButton(
            onClick = callbacks.onQuickConnect,
            enabled = !state.isQuickConnecting,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(LoginQuickConnectButtonTag)
                .height(48.dp)
        ) {
            Text(stringResource(R.string.login_quick_connect_button))
        }
    } else {
        Text(
            text = stringResource(R.string.login_quick_connect_disabled),
            color = scheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth()
        )
    }

    Spacer(modifier = Modifier.height(20.dp))

    Text(
        text = stringResource(R.string.login_manual_title),
        color = scheme.onBackground,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(12.dp))

    Column(modifier = Modifier.testTag(LoginUsernameFieldTag)) {
        PurefinComplexTextField(
            label = stringResource(R.string.login_username_label),
            value = state.username,
            onValueChange = callbacks.onUsernameChange,
            placeholder = stringResource(R.string.login_username_placeholder),
            leadingIcon = Icons.Default.Person,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) }
            )
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    Column(modifier = Modifier.testTag(LoginPasswordFieldTag)) {
        PurefinPasswordField(
            label = stringResource(R.string.login_password_label),
            value = state.password,
            onValueChange = callbacks.onPasswordChange,
            placeholder = stringResource(R.string.login_password_placeholder),
            leadingIcon = Icons.Default.Lock,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (!state.isQuickConnecting && state.username.isNotBlank()) callbacks.onConnect() }
            ),
            isError = state.errorMessage != null,
            supportingText = state.errorMessage?.let { { ErrorText(it) } }
        )
    }

    Spacer(modifier = Modifier.height(24.dp))

    PurefinTextButton(
        content = { Text(stringResource(R.string.login_connect_button)) },
        onClick = callbacks.onConnect,
        enabled = !state.isQuickConnecting && state.username.isNotBlank(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(LoginConnectButtonTag)
            .height(48.dp)
    )
}

@Composable
private fun ErrorText(message: String) {
    Text(
        text = message,
        modifier = Modifier.testTag(LoginErrorMessageTag)
    )
}

internal const val LoginContentTag = "login-content"
internal const val LoginFindServerButtonTag = "login-find-server-button"
internal const val LoginServerUrlFieldTag = "login-server-url-field"
internal const val LoginDiscoveredServerTagPrefix = "login-discovered-server-"
internal const val LoginChangeServerButtonTag = "login-change-server-button"
internal const val LoginUsernameFieldTag = "login-username-field"
internal const val LoginPasswordFieldTag = "login-password-field"
internal const val LoginQuickConnectButtonTag = "login-quick-connect-button"
internal const val LoginQuickConnectCodeTag = "login-quick-connect-code"
internal const val LoginQuickConnectCancelButtonTag = "login-quick-connect-cancel-button"
internal const val LoginConnectButtonTag = "login-connect-button"
internal const val LoginErrorMessageTag = "login-error-message"
