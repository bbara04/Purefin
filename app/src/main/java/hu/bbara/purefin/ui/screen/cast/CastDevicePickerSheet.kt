package hu.bbara.purefin.ui.screen.cast

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.SpeakerGroup
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hu.bbara.purefin.R
import hu.bbara.purefin.cast.CastConnectionState
import hu.bbara.purefin.cast.CastDevice
import hu.bbara.purefin.cast.CastDeviceType
import hu.bbara.purefin.cast.CastViewModel

/** Bottom sheet listing the Cast devices on the network. Closes itself once a session is connected. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CastDevicePickerSheet(
    onDismiss: () -> Unit,
    viewModel: CastViewModel = hiltViewModel(),
) {
    val devices by viewModel.devices.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()

    DisposableEffect(viewModel) {
        viewModel.startDiscovery()
        onDispose { viewModel.stopDiscovery() }
    }
    LaunchedEffect(connectionState) {
        if (connectionState is CastConnectionState.Connected) onDismiss()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.cast_picker_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )
        if (devices.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp)
            ) {
                LoadingIndicator(modifier = Modifier.size(64.dp))
                Text(
                    text = stringResource(R.string.cast_searching),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 16.dp)
                )
                Text(
                    text = stringResource(R.string.cast_searching_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        } else {
            LazyColumn {
                items(devices, key = { it.id }) { device ->
                    CastDeviceItem(device = device, onClick = { viewModel.selectDevice(device.id) })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CastDeviceItem(device: CastDevice, onClick: () -> Unit) {
    ListItem(
        leadingContent = {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = when (device.type) {
                        CastDeviceType.Tv -> Icons.Outlined.Tv
                        CastDeviceType.Speaker -> Icons.Outlined.Speaker
                        CastDeviceType.Group -> Icons.Outlined.SpeakerGroup
                        CastDeviceType.Other -> Icons.Outlined.Cast
                    },
                    contentDescription = null,
                    modifier = Modifier.padding(8.dp),
                )
            }
        },
        headlineContent = { Text(device.name) },
        supportingContent = device.description?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
        trailingContent = if (device.isConnecting) {
            { LoadingIndicator(modifier = Modifier.size(24.dp)) }
        } else {
            null
        },
        modifier = Modifier.clickable(enabled = !device.isConnecting, onClick = onClick),
    )
}
