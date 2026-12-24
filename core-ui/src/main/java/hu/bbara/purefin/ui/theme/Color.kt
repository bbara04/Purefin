package hu.bbara.purefin.ui.theme

import androidx.compose.ui.graphics.Color

private fun hslColor(hue: Float, saturation: Float, lightness: Float): Color =
    Color.hsl(hue = hue, saturation = saturation / 100f, lightness = lightness / 100f)


val primaryDark = hslColor(260f, 85f, 60f)
val onPrimaryDark = hslColor(255f, 0f, 100f)
val secondaryDark = hslColor(255f, 0f, 40f)
val onSecondaryDark = hslColor(255f, 0f, 100f)
val tertiaryDark = hslColor(255f, 0f, 65f)
val onTertiaryDark = hslColor(255f, 0f, 12f)
val errorDark = hslColor(7f, 100f, 84f)
val onErrorDark = hslColor(357f, 100f, 21f)
val errorContainerDark = hslColor(355f, 100f, 29f)
val onErrorContainerDark = hslColor(6f, 100f, 92f)
val backgroundDark = hslColor(255f, 10f, 8f)
val onBackgroundDark = hslColor(255f, 0f, 100f)
val surfaceDark = hslColor(255f, 10f, 16f)
val onSurfaceDark = hslColor(255f, 0f, 100f)
val primaryContainerDark = primaryDark
val onPrimaryContainerDark = onPrimaryDark
val secondaryContainerDark = secondaryDark
val onSecondaryContainerDark = onSecondaryDark
val tertiaryContainerDark = tertiaryDark
val onTertiaryContainerDark = onTertiaryDark
val surfaceContainerDark = surfaceDark
val surfaceVariantDark = hslColor(255f, 8f, 24f)
val onSurfaceVariantDark = hslColor(255f, 10f, 80f)
val outlineDark = hslColor(255f, 6f, 58f)
val outlineVariantDark = hslColor(255f, 8f, 30f)
val surfaceDimDark = backgroundDark
val surfaceBrightDark = hslColor(255f, 10f, 24f)
val surfaceContainerLowestDark = hslColor(255f, 10f, 5f)
val surfaceContainerLowDark = hslColor(255f, 10f, 12f)
val surfaceContainerHighDark = hslColor(255f, 10f, 20f)
val surfaceContainerHighestDark = hslColor(255f, 10f, 24f)
val inverseSurfaceDark = hslColor(255f, 10f, 90f)
val inverseOnSurfaceDark = hslColor(255f, 10f, 16f)
val inversePrimaryDark = hslColor(260f, 60f, 40f)
val scrimDark = hslColor(0f, 0f, 0f)
val surfaceTintDark = primaryDark

val primaryLight = hslColor(260f, 70f, 48f)
val onPrimaryLight = hslColor(255f, 0f, 100f)
val secondaryLight = hslColor(255f, 8f, 40f)
val onSecondaryLight = hslColor(255f, 0f, 100f)
val tertiaryLight = hslColor(255f, 6f, 32f)
val onTertiaryLight = hslColor(255f, 0f, 100f)
val errorLight = hslColor(0f, 75f, 42f)
val onErrorLight = hslColor(255f, 0f, 100f)
val errorContainerLight = hslColor(6f, 100f, 92f)
val onErrorContainerLight = hslColor(357f, 100f, 16f)
val backgroundLight = hslColor(255f, 30f, 98f)
val onBackgroundLight = hslColor(255f, 10f, 10f)
val surfaceLight = hslColor(255f, 24f, 97f)
val onSurfaceLight = hslColor(255f, 10f, 10f)
val primaryContainerLight = hslColor(260f, 85f, 90f)
val onPrimaryContainerLight = hslColor(260f, 80f, 22f)
val secondaryContainerLight = hslColor(255f, 20f, 89f)
val onSecondaryContainerLight = hslColor(255f, 15f, 14f)
val tertiaryContainerLight = hslColor(255f, 10f, 86f)
val onTertiaryContainerLight = hslColor(255f, 10f, 12f)
val surfaceContainerLight = hslColor(255f, 22f, 94f)
val surfaceVariantLight = hslColor(255f, 16f, 90f)
val onSurfaceVariantLight = hslColor(255f, 8f, 30f)
val outlineLight = hslColor(255f, 6f, 46f)
val outlineVariantLight = hslColor(255f, 12f, 79f)
val surfaceDimLight = hslColor(255f, 14f, 87f)
val surfaceBrightLight = hslColor(255f, 30f, 98f)
val surfaceContainerLowestLight = hslColor(255f, 0f, 100f)
val surfaceContainerLowLight = hslColor(255f, 24f, 96f)
val surfaceContainerHighLight = hslColor(255f, 20f, 92f)
val surfaceContainerHighestLight = hslColor(255f, 18f, 90f)
val inverseSurfaceLight = hslColor(255f, 8f, 19f)
val inverseOnSurfaceLight = hslColor(255f, 20f, 95f)
val inversePrimaryLight = hslColor(260f, 90f, 80f)
val scrimLight = hslColor(0f, 0f, 0f)
val surfaceTintLight = hslColor(260f, 70f, 48f)
