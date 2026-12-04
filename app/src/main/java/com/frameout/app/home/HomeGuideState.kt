package com.frameout.app.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.frameout.core.prefs.AppPrefs
import com.frameout.core.util.HomeStrings

internal enum class HomeGuideStep { Pro, Tools, Quick }

internal fun HomeGuideStep.title(): String = when (this) {
    HomeGuideStep.Pro -> HomeStrings.guideProTitle()
    HomeGuideStep.Tools -> HomeStrings.guideToolsTitle()
    HomeGuideStep.Quick -> HomeStrings.guideQuickTitle()
}

internal fun HomeGuideStep.body(): String = when (this) {
    HomeGuideStep.Pro -> HomeStrings.guideProBody()
    HomeGuideStep.Tools -> HomeStrings.guideToolsBody()
    HomeGuideStep.Quick -> HomeStrings.guideQuickBody()
}

private const val MIN_SIDE = 8f

internal class HomeGuideState(private val prefs: AppPrefs) {
    private val bounds = mutableStateMapOf<HomeGuideStep, Rect>()
    var visible by mutableStateOf(!prefs.homeGuideSeen())
        private set
    var index by mutableIntStateOf(0)
        private set

    fun report(step: HomeGuideStep, rect: Rect) {
        if (bounds[step] != rect) bounds[step] = rect
    }

    fun boundsOf(step: HomeGuideStep): Rect? = bounds[step]

    fun steps(): List<HomeGuideStep> = HomeGuideStep.values().filter { step ->
        bounds[step]?.let { it.width > MIN_SIDE && it.height > MIN_SIDE } == true
    }

    fun ready(): Boolean = listOf(HomeGuideStep.Pro, HomeGuideStep.Tools).all { step ->
        bounds[step]?.let { it.width > MIN_SIDE && it.height > MIN_SIDE } == true
    }

    fun next() {
        if (index >= steps().lastIndex) finish() else index++
    }

    fun finish() {
        prefs.markHomeGuideSeen()
        visible = false
    }
}

internal val LocalHomeGuide = compositionLocalOf<HomeGuideState?> { null }

@Composable
internal fun Modifier.homeGuideTarget(step: HomeGuideStep): Modifier {
    val guide = LocalHomeGuide.current ?: return this
    if (!guide.visible) return this
    return onGloballyPositioned { guide.report(step, it.boundsInWindow()) }
}

internal fun Modifier.homeGuideTargetIn(guide: HomeGuideState?, step: HomeGuideStep): Modifier {
    if (guide == null || !guide.visible) return this
    return onGloballyPositioned { guide.report(step, it.boundsInWindow()) }
}
