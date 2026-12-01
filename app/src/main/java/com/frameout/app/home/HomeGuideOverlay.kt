package com.frameout.app.home

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import com.frameout.app.trim.GuideStage

@Composable
internal fun HomeGuideOverlay(guide: HomeGuideState) {
    BackHandler(enabled = guide.visible) { guide.finish() }
    val steps = guide.steps()
    val position = guide.index.coerceAtMost((steps.size - 1).coerceAtLeast(0))
    val step = steps.getOrNull(position)
    GuideStage(
        total = steps.size,
        position = position,
        bounds = step?.let { guide.boundsOf(it) },
        title = step?.title().orEmpty(),
        body = step?.body().orEmpty(),
        onSkip = guide::finish,
        onNext = guide::next
    )
}
