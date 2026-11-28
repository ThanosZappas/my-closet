package com.mycloset.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mycloset.AppContainer
import com.mycloset.R
import com.mycloset.container
import com.mycloset.ui.theme.ClosetTheme
import com.mycloset.ui.theme.ClosetType

object Routes {
    const val CLOSET = "closet"
    const val TODAY = "today"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val DETAILS = "outfit/{id}"
    const val EDITOR = "edit?id={id}"
    val topLevel = setOf(CLOSET, TODAY, STATS, SETTINGS)
    fun details(id: Long) = "outfit/$id"
    fun editor(id: Long = 0) = "edit?id=$id"
}

/** Builds a ViewModel from the app's dependencies, scoped to the current nav destination. */
@Composable
inline fun <reified VM : ViewModel> closetViewModel(
    crossinline create: (AppContainer, SavedStateHandle) -> VM,
): VM {
    val container = LocalContext.current.container
    return viewModel(factory = viewModelFactory { initializer { create(container, createSavedStateHandle()) } })
}

val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** The outfit photo flies from the closet grid into the details page. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPhoto(outfitId: Long): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val animated = LocalNavAnimatedScope.current ?: return this
    return with(shared) {
        this@sharedPhoto.sharedElement(
            sharedContentState = rememberSharedContentState("photo-$outfitId"),
            animatedVisibilityScope = animated,
        )
    }
}

@Composable
fun ClosetSnackbar(data: SnackbarData) {
    val c = ClosetTheme.colors
    Snackbar(
        snackbarData = data,
        shape = RoundedCornerShape(18.dp),
        containerColor = if (c.isDark) c.surfaceHigh else c.text,
        contentColor = if (c.isDark) c.text else c.background,
        actionColor = if (c.isDark) c.text else c.bar2,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

private data class NavItem(val route: String, val label: Int, val icon: ImageVector, val selectedIcon: ImageVector)

private val leftItems = listOf(
    NavItem(Routes.CLOSET, R.string.nav_closet, Icons.Outlined.Checkroom, Icons.Rounded.Checkroom),
    NavItem(Routes.TODAY, R.string.nav_today, Icons.Outlined.WbSunny, Icons.Rounded.WbSunny),
)
private val rightItems = listOf(
    NavItem(Routes.STATS, R.string.nav_stats, Icons.Outlined.Insights, Icons.Rounded.Insights),
    NavItem(Routes.SETTINGS, R.string.nav_settings, Icons.Outlined.Settings, Icons.Rounded.Settings),
)

/** Floating pill bar with a raised Add button in the middle. */
@Composable
fun FloatingNavBar(
    current: String?,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = ClosetTheme.colors
    val pill = RoundedCornerShape(34.dp)
    val haptics = LocalHapticFeedback.current
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .height(92.dp),
    ) {
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(68.dp)
                .softShadow(pill, 22.dp)
                .clip(pill)
                .background(c.navBg)
                .border(1.dp, c.line, pill)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            leftItems.forEach { NavButton(it, it.route == current) { onSelect(it.route) } }
            Spacer(Modifier.width(64.dp))
            rightItems.forEach { NavButton(it, it.route == current) { onSelect(it.route) } }
        }
        val addLabel = stringResource(R.string.nav_add)
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = 2.dp)
                .size(64.dp)
                .softShadow(CircleShape, 16.dp)
                .clip(CircleShape)
                .background(c.background)
                .padding(5.dp)
                .clip(CircleShape)
                .background(c.fab)
                .pressable(scaleDown = 0.9f) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onAdd()
                }
                .semantics { contentDescription = addLabel },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Add, null, tint = c.onFab, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun NavButton(item: NavItem, selected: Boolean, onClick: () -> Unit) {
    val c = ClosetTheme.colors
    val tint by animateColorAsState(if (selected) c.text else c.text3, label = "navTint")
    val dot by animateDpAsState(if (selected) 4.dp else 0.dp, label = "navDot")
    Column(
        Modifier
            .width(60.dp)
            .pressable(scaleDown = 0.88f, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(if (selected) item.selectedIcon else item.icon, null, tint = tint, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(3.dp))
        Text(stringResource(item.label), style = ClosetType.navLabel, color = tint, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        Box(Modifier.size(dot).clip(CircleShape).background(c.accent))
    }
}
