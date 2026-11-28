package hu.bbara.purefin.ui.common.button

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CircularIconButton(
    icon: ImageVector,
    contentDescription: String?,
    containerColor: Color,
    iconColor: Color,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusedScale: Float = 1f,
    focusedBackgroundColor: Color = containerColor,
    pressShapes: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        label = "scale"
    )
    val backgroundColor by animateColorAsState(
        targetValue = if (isFocused) focusedBackgroundColor else containerColor,
        label = "background"
    )
    val iconSize = (size - 24.dp).coerceAtLeast(0.dp)

    val buttonModifier = modifier
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .size(size)
        .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
    val buttonColors = IconButtonDefaults.filledIconButtonColors(
        containerColor = backgroundColor,
        contentColor = iconColor
    )
    val buttonContent: @Composable () -> Unit = {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(iconSize)
        )
    }

    if (pressShapes) {
        FilledIconButton(
            onClick = onClick,
            shapes = IconButtonDefaults.shapes(),
            colors = buttonColors,
            modifier = buttonModifier,
            content = buttonContent
        )
    } else {
        FilledIconButton(
            onClick = onClick,
            colors = buttonColors,
            shape = CircleShape,
            modifier = buttonModifier,
            content = buttonContent
        )
    }
}
