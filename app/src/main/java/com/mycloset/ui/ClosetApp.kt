package com.mycloset.ui

import android.graphics.Color.TRANSPARENT
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mycloset.AppContainer
import com.mycloset.R
import com.mycloset.data.ThemeMode
import com.mycloset.ui.closet.ClosetScreen
import com.mycloset.ui.components.ClosetSnackbar
import com.mycloset.ui.components.FloatingNavBar
import com.mycloset.ui.components.LocalNavAnimatedScope
import com.mycloset.ui.components.LocalSharedScope
import com.mycloset.ui.components.LocalSnackbar
import com.mycloset.ui.components.Routes
import com.mycloset.ui.details.DetailsScreen
import com.mycloset.ui.editor.EditorScreen
import com.mycloset.ui.settings.SettingsScreen
import com.mycloset.ui.stats.StatsScreen
import com.mycloset.ui.theme.MyClosetTheme
import com.mycloset.ui.theme.OceanColors
import com.mycloset.ui.theme.WineColors
import com.mycloset.ui.today.TodayScreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ClosetApp(container: AppContainer, startRoute: String? = null) {
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val colors = when (settings.theme) {
        ThemeMode.SYSTEM -> if (systemDark) WineColors else OceanColors
        ThemeMode.WINE -> WineColors
        ThemeMode.OCEAN -> OceanColors
    }
    val activity = LocalActivity.current as? ComponentActivity
    LaunchedEffect(colors.isDark) {
        val style = if (colors.isDark) SystemBarStyle.dark(TRANSPARENT) else SystemBarStyle.light(TRANSPARENT, TRANSPARENT)
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    MyClosetTheme(colors) {
        val nav = rememberNavController()
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val context = LocalContext.current
        val entry by nav.currentBackStackEntryAsState()
        val route = entry?.destination?.route
        val showNav = route in Routes.topLevel

        fun openTab(target: String) {
            nav.navigate(target) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        fun deleted(id: Long) {
            scope.launch {
                container.outfits.softDelete(id)
                snackbar.currentSnackbarData?.dismiss()
                val result = snackbar.showSnackbar(
                    message = context.getString(R.string.outfit_deleted),
                    actionLabel = context.getString(R.string.action_undo),
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) container.outfits.restore(id)
                else container.outfits.purgeDeleted()
            }
        }

        LaunchedEffect(startRoute) {
            val target = startRoute ?: return@LaunchedEffect
            if (target in Routes.topLevel) openTab(target) else nav.navigate(target)
        }

        CompositionLocalProvider(LocalSnackbar provides snackbar) {
            Box(Modifier.fillMaxSize().background(colors.background)) {
                SharedTransitionLayout {
                    CompositionLocalProvider(LocalSharedScope provides this) {
                        NavHost(
                            navController = nav,
                            startDestination = Routes.CLOSET,
                            enterTransition = { fadeIn(tween(240, delayMillis = 60)) },
                            exitTransition = { fadeOut(tween(160)) },
                            popEnterTransition = { fadeIn(tween(240, delayMillis = 60)) },
                            popExitTransition = { fadeOut(tween(160)) },
                        ) {
                            composable(Routes.CLOSET) {
                                Scoped(this) {
                                    ClosetScreen(
                                        onOpen = { nav.navigate(Routes.details(it)) },
                                        onAdd = { nav.navigate(Routes.editor()) },
                                    )
                                }
                            }
                            composable(Routes.TODAY) {
                                Scoped(this) {
                                    TodayScreen(
                                        onOpen = { nav.navigate(Routes.details(it)) },
                                        onAdd = { nav.navigate(Routes.editor()) },
                                    )
                                }
                            }
                            composable(Routes.STATS) {
                                Scoped(this) { StatsScreen(onOpen = { nav.navigate(Routes.details(it)) }) }
                            }
                            composable(Routes.SETTINGS) {
                                Scoped(this) { SettingsScreen() }
                            }
                            composable(
                                Routes.DETAILS,
                                arguments = listOf(navArgument("id") { type = NavType.LongType }),
                            ) {
                                Scoped(this) {
                                    DetailsScreen(
                                        onBack = { nav.popBackStack() },
                                        onEdit = { id -> nav.navigate(Routes.editor(id)) },
                                        onDelete = { id ->
                                            nav.popBackStack()
                                            deleted(id)
                                        },
                                    )
                                }
                            }
                            composable(
                                Routes.EDITOR,
                                arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L }),
                                enterTransition = { slideInVertically(tween(340)) { it / 5 } + fadeIn(tween(260)) },
                                exitTransition = { fadeOut(tween(160)) },
                                popEnterTransition = { fadeIn(tween(240)) },
                                popExitTransition = { slideOutVertically(tween(280)) { it / 5 } + fadeOut(tween(220)) },
                            ) {
                                Scoped(this) {
                                    EditorScreen(
                                        onClose = { nav.popBackStack() },
                                        onSaved = { id, isNew ->
                                            nav.popBackStack()
                                            if (isNew) nav.navigate(Routes.details(id))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showNav,
                    enter = slideInVertically(tween(320)) { it } + fadeIn(),
                    exit = slideOutVertically(tween(240)) { it } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    Box(Modifier.fillMaxWidth()) {
                        // Fades the content out under the bar and the system navigation.
                        Box(
                            Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        0f to colors.background.copy(alpha = 0f),
                                        0.5f to colors.background.copy(alpha = 0.85f),
                                        1f to colors.background,
                                    ),
                                ),
                        )
                        FloatingNavBar(
                            current = route,
                            onSelect = ::openTab,
                            onAdd = { nav.navigate(Routes.editor()) },
                        )
                    }
                }

                SnackbarHost(
                    hostState = snackbar,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = if (showNav) 108.dp else 20.dp),
                ) { ClosetSnackbar(it) }
            }
        }
    }
}

@Composable
private fun Scoped(scope: AnimatedContentScope, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavAnimatedScope provides scope, content = content)
}
