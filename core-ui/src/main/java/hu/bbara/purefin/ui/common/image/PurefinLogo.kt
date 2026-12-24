package hu.bbara.purefin.ui.common.image

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import hu.bbara.purefin.core.ui.R

@Composable
fun PurefinLogo(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF7C42F0)
) {
    Icon(
        painter = painterResource(id = R.drawable.purefin_logo_tintable),
        contentDescription = stringResource(R.string.purefin_logo_description),
        modifier = modifier,
        tint = color
    )
}
