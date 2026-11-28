package hu.bbara.purefin.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import hu.bbara.purefin.R
import hu.bbara.purefin.ui.screen.cast.CastMiniController

@Composable
fun AppBottomBar(
    selectedTab: Int,
    isOnline: Boolean,
    onTabSelected: (Int) -> Unit
) {
    Column {
    CastMiniController()
    ShortNavigationBar(
        modifier = Modifier.testTag(BottomNavigationTag)
    ) {
        if (isOnline) {
            ShortNavigationBarItem(
                selected = selectedTab == 0,
                onClick = { onTabSelected(0) },
                modifier = Modifier.testTag(BottomNavigationHomeTag),
                icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                label = { Text(stringResource(R.string.main_nav_home)) }
            )
            ShortNavigationBarItem(
                selected = selectedTab == 1,
                onClick = { onTabSelected(1) },
                modifier = Modifier.testTag(BottomNavigationLibrariesTag),
                icon = { Icon(Icons.Outlined.Collections, contentDescription = null) },
                label = { Text(stringResource(R.string.main_nav_libraries)) }
            )
        }
        ShortNavigationBarItem(
            selected = !isOnline || selectedTab == 2,
            onClick = { onTabSelected(2) },
            modifier = Modifier.testTag(BottomNavigationDownloadsTag),
            icon = { Icon(Icons.Outlined.Download, contentDescription = null) },
            label = { Text(stringResource(R.string.main_nav_downloads)) }
        )
    }
    }
}

internal const val BottomNavigationTag = "bottom-navigation"
internal const val BottomNavigationHomeTag = "bottom-navigation-home"
internal const val BottomNavigationLibrariesTag = "bottom-navigation-libraries"
internal const val BottomNavigationDownloadsTag = "bottom-navigation-downloads"
