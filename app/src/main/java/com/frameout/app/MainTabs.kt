package com.frameout.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.frameout.core.util.FrameStrings
import com.frameout.core.util.HomeStrings
import com.frameout.designsystem.a11y.LocalSystemA11y
import com.frameout.designsystem.dock.DockItem
import com.frameout.designsystem.dock.DockCoverState
import com.frameout.designsystem.dock.FrameDock
import com.frameout.designsystem.dock.LocalDockCover
import com.frameout.designsystem.dock.LocalDockActive
import com.frameout.designsystem.icons.FrameIcons
import kotlinx.coroutines.delay

internal class TabNav(val onSelect: (AppRoute) -> Unit, val onOpenProject: (Long) -> Unit = {})

internal val LocalTabNav = staticCompositionLocalOf { TabNav({ }, { }) }

internal val LocalTabActive = staticCompositionLocalOf { true }

internal class DockSpec(val owner: Int, val items: List<DockItem>, val sideFab: (@Composable () -> Unit)?)

internal class DockHost {
    var spec by mutableStateOf<DockSpec?>(null)
}

private val EmptyDockFab: @Composable () -> Unit = {}

internal val LocalDockHost = staticCompositionLocalOf<DockHost?> { null }

private val TabRoutes: List<AppRoute> = listOf(AppRoute.Home, AppRoute.Library, AppRoute.Settings)

private const val TAB_SLIDE_MS = 300
private const val TAB_OUT_MS = 90
private const val TAB_IN_MS = 210
private const val TAB_REDUCED_FADE_MS = 90
private const val TAB_WARM_START_MS = 450L
private const val TAB_WARM_STEP_MS = 120L
private val TabSlide = 30.dp

@Composable
internal fun MainTabs(
    selected: AppRoute,
    onSelect: (AppRoute) -> Unit,
    onOpenProject: (Long) -> Unit,
    atRoot: Boolean,
    home: @Composable () -> Unit,
    library: @Composable () -> Unit,
    settings: @Composable () -> Unit
) {
    val index = TabRoutes.indexOf(selected).coerceAtLeast(0)
    val reduceMotion = LocalSystemA11y.current.reduceMotion
    val composed = remember { mutableStateListOf(false, false, false).also { it[index] = true } }
    val settled = remember { mutableStateListOf(false, false, false).also { it[index] = true } }
    LaunchedEffect(index) {
        if (!composed[index]) {
            composed[index] = true
            withFrameNanos { }
            withFrameNanos { }
        }
        settled[index] = true
    }
    LaunchedEffect(Unit) {
        delay(TAB_WARM_START_MS)
        repeat(TabRoutes.size - 1) {
            val next = composed.indexOfFirst { !it }
            if (next >= 0) {
                composed[next] = true
                withFrameNanos { }
                withFrameNanos { }
                settled[next] = true
            }
            delay(TAB_WARM_STEP_MS)
        }
    }
    val tracker = remember { intArrayOf(index, index) }
    if (tracker[1] != index) {
        tracker[0] = tracker[1]
        tracker[1] = index
    }
    val previous = tracker[0]
    val latest by rememberUpdatedState(onSelect)
    val latestOpen by rememberUpdatedState(onOpenProject)
    val nav = remember { TabNav({ latest(it) }, { latestOpen(it) }) }
    BackHandler(enabled = atRoot && index != 0) { nav.onSelect(AppRoute.Home) }
    val dockHost = remember { DockHost() }
    val dockCover = remember { DockCoverState() }
    val dockVisible by animateFloatAsState(if (dockCover.count > 0) 0f else 1f, tween(140), label = "dockCover")
    CompositionLocalProvider(LocalTabNav provides nav, LocalDockHost provides dockHost, LocalDockCover provides dockCover) {
        Box(Modifier.fillMaxSize()) {
            TabPage(0, index, previous, reduceMotion, composed[0], settled[0], home)
            TabPage(1, index, previous, reduceMotion, composed[1], settled[1], library)
            TabPage(2, index, previous, reduceMotion, composed[2], settled[2], settings)
            val spec = dockHost.spec
            if (spec != null && (dockCover.count == 0 || dockVisible > 0.01f)) {
                PreferredFrameTheme {
                    CompositionLocalProvider(LocalDockActive provides true) {
                        FrameDock(
                            items = spec.items,
                            modifier = Modifier.fillMaxSize().zIndex(2f).graphicsLayer { alpha = dockVisible },
                            sideFab = spec.sideFab ?: EmptyDockFab
                        )
                    }
                }
            }
        }
    }
}

private fun inactiveTabModifier(active: Boolean): Modifier = if (active) Modifier else Modifier
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
    }
    .clearAndSetSemantics { }

@Composable
private fun TabPage(page: Int, current: Int, previous: Int, reduceMotion: Boolean, composed: Boolean, settled: Boolean, content: @Composable () -> Unit) {
    val active = page == current
    val show = active && settled
    if (!active && !composed) return
    val alpha by animateFloatAsState(
        targetValue = if (show) 1f else 0f,
        animationSpec = when {
            reduceMotion -> tween(TAB_REDUCED_FADE_MS, easing = LinearOutSlowInEasing)
            show -> tween(TAB_IN_MS, delayMillis = TAB_OUT_MS, easing = LinearOutSlowInEasing)
            else -> tween(TAB_OUT_MS, easing = FastOutLinearInEasing)
        },
        label = "tabAlpha"
    )
    val slide by animateFloatAsState(
        targetValue = if (show) 1f else 0f,
        animationSpec = tween(TAB_SLIDE_MS, easing = FastOutSlowInEasing),
        label = "tabSlide"
    )
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val towards = if (active) previous < page else page > current
    val side = (if (towards) 1f else -1f) * (if (rtl) -1f else 1f)
    val inactive = inactiveTabModifier(active)
    Box(
        Modifier
            .fillMaxSize()
            .zIndex(if (active) 1f else 0f)
            .graphicsLayer {
                this.alpha = alpha
                translationX = if (reduceMotion) 0f else side * TabSlide.toPx() * (1f - slide)
            }
            .then(inactive)
    ) {
        CompositionLocalProvider(LocalTabActive provides active, LocalDockActive provides active) { content() }
    }
}

@Composable
private fun rememberLibraryBadge(selfIndex: Int): String? {
    val app = LocalContext.current.applicationContext as FrameOutApp
    val prefs = app.container.prefs
    val latest by remember { app.container.projects.observeLatestActivity() }.collectAsState(initial = 0L)
    val seen by prefs.libraryDotSeen.collectAsState()
    val active = LocalTabActive.current
    val label = HomeStrings.libraryNewProject()
    LaunchedEffect(seen == 0L) {
        if (seen == 0L) prefs.markLibraryDotSeen(System.currentTimeMillis())
    }
    LaunchedEffect(selfIndex, active, latest) {
        if (selfIndex == 1 && active && latest > seen) prefs.markLibraryDotSeen(latest)
    }
    return if (selfIndex != 1 && seen > 0L && latest > seen) label else null
}

@Composable
internal fun MainTabBar(selfIndex: Int, sideFab: (@Composable () -> Unit)? = null) {
    val nav = LocalTabNav.current
    val homeLabel = HomeStrings.home()
    val libraryLabel = FrameStrings.library()
    val settingsLabel = FrameStrings.settings()
    val libraryBadge = rememberLibraryBadge(selfIndex)
    val items = remember(selfIndex, nav, homeLabel, libraryLabel, settingsLabel, libraryBadge) {
        listOf(
            DockItem(
                "home", homeLabel, FrameIcons.Home, selectedIcon = FrameIcons.HomeFilled,
                selected = selfIndex == 0, onClick = { if (selfIndex != 0) nav.onSelect(AppRoute.Home) }
            ),
            DockItem(
                "library", libraryLabel, FrameIcons.Library, selectedIcon = FrameIcons.LibraryFilled,
                selected = selfIndex == 1, badge = libraryBadge, onClick = { if (selfIndex != 1) nav.onSelect(AppRoute.Library) }
            ),
            DockItem(
                "settings", settingsLabel, FrameIcons.Settings, selectedIcon = FrameIcons.SettingsFilled,
                selected = selfIndex == 2, onClick = { if (selfIndex != 2) nav.onSelect(AppRoute.Settings) }
            )
        )
    }
    val host = LocalDockHost.current
    if (host == null) {
        FrameDock(items = items, modifier = Modifier.fillMaxSize(), sideFab = sideFab)
        return
    }
    if (!LocalTabActive.current) return
    SideEffect {
        val current = host.spec
        if (current == null || current.owner != selfIndex || current.items !== items || current.sideFab !== sideFab) {
            host.spec = DockSpec(selfIndex, items, sideFab)
        }
    }
    DisposableEffect(host, selfIndex) {
        onDispose { if (host.spec?.owner == selfIndex) host.spec = null }
    }
}
