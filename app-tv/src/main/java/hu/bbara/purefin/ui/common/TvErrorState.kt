package hu.bbara.purefin.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import hu.bbara.purefin.tv.R
import kotlinx.coroutines.delay

@Composable
fun TvErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = stringResource(R.string.tv_error_retry_label),
) {
    val retryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { retryFocusRequester.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onRetry,
            modifier = Modifier.focusRequester(retryFocusRequester)
        ) {
            Text(retryLabel)
        }
    }
}

/**
 * Returns true only after [isEmpty] has stayed true for [delayMillis], so an empty state is not
 * flashed (and does not steal focus) while the first load is still in flight.
 */
@Composable
fun rememberSettledEmpty(isEmpty: Boolean, delayMillis: Long = 3_000L): Boolean {
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(isEmpty) {
        settled = false
        if (isEmpty) {
            delay(delayMillis)
            settled = true
        }
    }
    return isEmpty && settled
}
