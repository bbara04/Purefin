package hu.bbara.purefin.ui.common.text

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import hu.bbara.purefin.core.text.UiText
import hu.bbara.purefin.core.text.resolve

@Composable
fun UiText.asString(): String {
    // Reading the configuration makes the text recompose after a locale change.
    LocalConfiguration.current
    return resolve(LocalContext.current)
}
