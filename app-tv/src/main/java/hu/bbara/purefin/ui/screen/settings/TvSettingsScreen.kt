package hu.bbara.purefin.ui.screen.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text as TvText
import hu.bbara.purefin.core.feature.account.AccountSwitcherViewModel
import hu.bbara.purefin.core.feature.settings.SettingsViewModel
import hu.bbara.purefin.core.settings.BooleanSetting
import hu.bbara.purefin.core.settings.DropdownSetting
import hu.bbara.purefin.core.settings.RangeSetting
import hu.bbara.purefin.core.settings.ReadOnlySetting
import hu.bbara.purefin.core.settings.SettingOption
import hu.bbara.purefin.core.settings.SettingSection
import hu.bbara.purefin.core.settings.SettingsOptions
import hu.bbara.purefin.core.text.resolve
import hu.bbara.purefin.ui.common.text.asString
import hu.bbara.purefin.core.settings.StringSetting
import hu.bbara.purefin.core.settings.VoidSetting
import hu.bbara.purefin.tv.R
import java.util.Locale

private const val LOGOUT_KEY = "logout"

@Composable
fun TvSettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
    onBack: () -> Unit = viewModel::onBack,
    accountViewModel: AccountSwitcherViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    var showAccountDialog by remember { mutableStateOf(false) }
    val allSettingGroups by viewModel.settingGroups.collectAsStateWithLifecycle()
    // TV has its own theme, so the theme setting is phone only.
    val settingGroups = allSettingGroups
        .map { group -> group.copy(options = group.options.filterNot { it.key == SettingsOptions.theme.key }) }
        .filter { it.options.isNotEmpty() }
    val context = LocalContext.current
    val initialFocusKey = settingGroups
        .flatMap { it.options }
        .firstOrNull { it is VoidSetting || it is BooleanSetting || it is DropdownSetting<*> }
        ?.key

    LaunchedEffect(viewModel, context) {
        viewModel.snackbarMessages.collect { message ->
            Toast.makeText(context, message.resolve(context), Toast.LENGTH_LONG).show()
        }
    }

    if (showAccountDialog) {
        TvAccountSwitcherDialog(
            viewModel = accountViewModel,
            onDismiss = { showAccountDialog = false }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TvSettingsTopBar(onBack = onBack)
        }
    ) { innerPadding ->
        // Not lazy: D-pad focus can't move to rows that are not composed yet.
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.tv_settings_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp)
            )

            settingGroups.forEach { group ->
                group.section.titleRes?.let { titleRes ->
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp)
                    )
                }

                group.options.forEach { option ->
                    key(option.key) {
                        Column {
                            TvSettingOptionItem(
                                option = option,
                                viewModel = viewModel,
                                requestInitialFocus = option.key == initialFocusKey
                            )
                            HorizontalDivider()
                        }
                    }
                }

                if (group.section == SettingSection.ACCOUNT) {
                    Column {
                        TvVoidSettingItem(
                            title = stringResource(R.string.tv_settings_switch_account),
                            onClick = {
                                accountViewModel.seedCurrentAccount()
                                showAccountDialog = true
                            }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun TvAccountSwitcherDialog(
    viewModel: AccountSwitcherViewModel,
    onDismiss: () -> Unit
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val isSwitching by viewModel.isSwitching.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tv_settings_switch_account)) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(accounts, key = { it.account.id }) { item ->
                    TvSettingRow(
                        title = "${item.account.userName} · ${item.account.serverName ?: item.account.serverUrl}",
                        onClick = {
                            if (item.isCurrent) {
                                onDismiss()
                            } else if (!isSwitching) {
                                viewModel.switchTo(item.account, onDone = onDismiss)
                            }
                        },
                        trailingContent = {
                            if (item.isCurrent) {
                                TvText(
                                    text = stringResource(R.string.tv_account_switcher_current),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    )
                }
                item {
                    TvSettingRow(
                        title = stringResource(R.string.tv_account_switcher_add),
                        onClick = {
                            if (!isSwitching) {
                                onDismiss()
                                viewModel.addAccount()
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tv_account_switcher_close))
            }
        }
    )
}

@Composable
private fun TvSettingOptionItem(
    option: SettingOption<*>,
    viewModel: SettingsViewModel,
    requestInitialFocus: Boolean
) {
    when (option) {
        is RangeSetting -> {
            val value by viewModel.value(option).collectAsStateWithLifecycle(initialValue = null)
            value?.let {
                TvNumberSettingItem(
                    title = option.title.asString(),
                    value = it,
                    valueRange = option.valueRange,
                    onValueChange = { value -> viewModel.set(option, value) }
                )
            }
        }

        is BooleanSetting -> {
            val value by viewModel.value(option).collectAsStateWithLifecycle(initialValue = null)
            value?.let {
                TvBooleanSettingItem(
                    title = option.title.asString(),
                    value = it,
                    onValueChange = { value -> viewModel.set(option, value) },
                    modifier = Modifier.initialFocus(requestInitialFocus)
                )
            }
        }

        is StringSetting -> {
            val value by viewModel.value(option).collectAsStateWithLifecycle(initialValue = null)
            value?.let {
                TvStringSettingItem(
                    title = option.title.asString(),
                    value = it,
                    onValueChange = { value -> viewModel.set(option, value) }
                )
            }
        }

        is ReadOnlySetting -> {
            TvReadOnlySettingItem(
                title = option.title.asString(),
                value = option.value
            )
        }

        is VoidSetting -> {
            TvVoidSettingItem(
                title = option.title.asString(),
                onClick = { viewModel.onClick(option) },
                titleColor = if (option.key == LOGOUT_KEY) {
                    MaterialTheme.colorScheme.error
                } else {
                    Color.Unspecified
                },
                modifier = Modifier.initialFocus(requestInitialFocus)
            )
        }

        is DropdownSetting<*> -> {
            TvDropdownSettingOptionItem(
                option = option,
                viewModel = viewModel,
                modifier = Modifier.initialFocus(requestInitialFocus)
            )
        }
    }
}

@Composable
private fun <T> TvDropdownSettingOptionItem(
    option: DropdownSetting<T>,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val value by viewModel.value(option).collectAsStateWithLifecycle(initialValue = null)
    value?.let {
        TvDropdownSettingItem(
            title = option.title.asString(),
            value = it,
            options = option.options,
            label = { option.label(it).asString() },
            onValueChange = { value -> viewModel.set(option, value) },
            modifier = modifier
        )
    }
}

@Composable
private fun TvSettingsTopBar(
    onBack: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.tv_settings_back_description)
            )
        }
    }
}

@Composable
private fun TvReadOnlySettingItem(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 16.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TvVoidSettingItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    titleColor: Color = Color.Unspecified
) {
    TvSettingRow(title = title, onClick = onClick, modifier = modifier, titleColor = titleColor)
}

@Composable
private fun <T> TvDropdownSettingItem(
    title: String,
    value: T,
    options: List<T>,
    onValueChange: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        TvSettingRow(
            title = title,
            onClick = { expanded = true },
            trailingContent = {
                TvText(
                    text = label(value),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option)) },
                    onClick = {
                        expanded = false
                        onValueChange(option)
                    }
                )
            }
        }
    }
}

@Composable
private fun TvNumberSettingItem(
    title: String,
    value: Double,
    valueRange: ClosedFloatingPointRange<Double>,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var sliderValue by remember(value) { mutableStateOf(value.toFloat()) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 16.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge
        )
        Text(
            text = String.format(Locale.US, "%.1f", sliderValue),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            onValueChangeFinished = { onValueChange(sliderValue.toDouble()) },
            valueRange = valueRange.start.toFloat()..valueRange.endInclusive.toFloat(),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun TvBooleanSettingItem(
    title: String,
    value: Boolean,
    onValueChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    TvSettingRow(
        title = title,
        onClick = { onValueChange(!value) },
        modifier = modifier,
        trailingContent = {
            // The row handles the click, so the switch itself must not take focus.
            Switch(
                checked = value,
                onCheckedChange = null
            )
        }
    )
}

@Composable
private fun TvStringSettingItem(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(title) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 16.dp)
    )
}

@Composable
private fun TvSettingRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null,
    titleColor: Color = Color.Unspecified
) {
    val scheme = MaterialTheme.colorScheme
    ListItem(
        selected = false,
        onClick = onClick,
        headlineContent = {
            TvText(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor
            )
        },
        trailingContent = trailingContent,
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.primaryContainer,
            focusedContentColor = scheme.onPrimaryContainer
        ),
        shape = ListItemDefaults.shape(shape = RoundedCornerShape(12.dp)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    )
}

@Composable
private fun Modifier.initialFocus(enabled: Boolean): Modifier {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(enabled) {
        if (enabled) {
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
        }
    }
    return if (enabled) focusRequester(focusRequester) else this
}
