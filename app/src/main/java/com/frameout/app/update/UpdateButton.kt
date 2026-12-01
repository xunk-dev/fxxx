package com.frameout.app.update

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.frameout.app.LocalTabActive
import com.frameout.core.util.UpdateStrings
import com.frameout.designsystem.a11y.LocalSystemA11y
import com.frameout.designsystem.a11y.frameClickable
import com.frameout.designsystem.components.FrameSpinner
import com.frameout.designsystem.components.FrameText
import com.frameout.designsystem.icons.FrameIconsExtra
import com.frameout.designsystem.theme.FrameTheme
import com.frameout.designsystem.theme.fieldFill
import com.frameout.designsystem.theme.frameHairline
import kotlinx.coroutines.delay

val LocalUpdateController = compositionLocalOf<UpdateController?> { null }

private const val INTRO_DELAY_MS = 900L
private const val INTRO_HOLD_MS = 2600L
private val ButtonHeight = 36.dp
private val SquareRadius = 12.dp
private val PillRadius = 18.dp

private var introPlayed = false

private class UpdateMotion(val accent: Float, val corner: Dp, val dot: Float)

private class IconKick(val pop: Animatable<Float, AnimationVector1D>, val nudge: Animatable<Float, AnimationVector1D>)

@Composable
fun UpdateIconButton(onUpToDate: (String) -> Unit, modifier: Modifier = Modifier) {
    val controller = LocalUpdateController.current ?: return
    val colors = FrameTheme.colors
    val reduce = LocalSystemA11y.current.reduceMotion
    val available = controller.available
    val busy = controller.checkingManually
    val expanded = rememberUpdateIntro(busy)
    val motion = rememberUpdateMotion(available, expanded, reduce)
    val kick = rememberIconKick(expanded, available, LocalTabActive.current, reduce)
    val tint = lerp(colors.onSurfaceVariant, colors.onPrimary, motion.accent)
    val description = if (available) UpdateStrings.title() else UpdateStrings.check()
    Box(
        modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .frameClickable {
                controller.checkManually { result ->
                    if (result == UpdateController.ManualResult.UpToDate) onUpToDate(UpdateStrings.upToDate())
                }
            }
            .semantics(mergeDescendants = true) { contentDescription = description },
        Alignment.Center
    ) {
        UpdateBody(available, expanded, busy, motion, kick, tint, reduce)
        if (motion.dot > 0f) UpdateDot(motion.dot)
    }
}

@Composable
private fun rememberUpdateIntro(busy: Boolean): Boolean {
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (introPlayed) return@LaunchedEffect
        introPlayed = true
        delay(INTRO_DELAY_MS)
        expanded = true
        delay(INTRO_HOLD_MS)
        expanded = false
    }
    LaunchedEffect(busy) { if (busy) expanded = false }
    return expanded
}

@Composable
private fun rememberUpdateMotion(available: Boolean, expanded: Boolean, reduce: Boolean): UpdateMotion {
    val accent by animateFloatAsState(
        if (available || expanded) 1f else 0f,
        if (reduce) tween(0) else tween(320, easing = FastOutSlowInEasing),
        label = "updateAccent"
    )
    val corner by animateDpAsState(
        if (expanded) PillRadius else SquareRadius,
        if (reduce) tween(0) else tween(380, easing = FastOutSlowInEasing),
        label = "updateCorner"
    )
    val dot by animateFloatAsState(
        if (available) 1f else 0f,
        if (reduce) tween(0) else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "updateDot"
    )
    return UpdateMotion(accent, corner, dot)
}

@Composable
private fun rememberIconKick(expanded: Boolean, available: Boolean, tabActive: Boolean, reduce: Boolean): IconKick {
    val pop = remember { Animatable(1f) }
    var wasExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            wasExpanded = true
        } else if (wasExpanded && !reduce) {
            delay(240)
            pop.animateTo(1.18f, tween(120, easing = FastOutSlowInEasing))
            pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
        }
    }
    val nudge = remember { Animatable(0f) }
    val nudgePx = with(LocalDensity.current) { 3.dp.toPx() }
    LaunchedEffect(available, tabActive) {
        if (available && tabActive && !reduce) {
            delay(350)
            nudge.animateTo(nudgePx, tween(130, easing = FastOutSlowInEasing))
            nudge.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
        }
    }
    return IconKick(pop, nudge)
}

@Composable
private fun UpdateBody(available: Boolean, expanded: Boolean, busy: Boolean, motion: UpdateMotion, kick: IconKick, tint: Color, reduce: Boolean) {
    val colors = FrameTheme.colors
    val shape = RoundedCornerShape(motion.corner)
    val accent = motion.accent
    val edge = lerp(frameHairline(), Color.Transparent, accent)
    val gradient = Brush.linearGradient(listOf(colors.primary, lerp(colors.primary, Color.Black, 0.35f)))
    Row(
        Modifier
            .height(ButtonHeight)
            .clip(shape)
            .background(colors.fieldFill)
            .drawBehind { drawRect(gradient, alpha = accent) }
            .border(1.dp, edge, shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UpdatePill(expanded, if (available) UpdateStrings.now() else UpdateStrings.check(), tint, reduce)
        Box(Modifier.size(ButtonHeight), Alignment.Center) { UpdateGlyph(busy, kick, tint) }
    }
}

@Composable
private fun UpdatePill(expanded: Boolean, label: String, tint: Color, reduce: Boolean) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val slide = if (reduce) tween<Float>(0) else tween<Float>(300, delayMillis = 120)
    AnimatedVisibility(
        visible = expanded,
        enter = expandHorizontally(
            if (reduce) tween(0) else tween(420, easing = FastOutSlowInEasing),
            expandFrom = Alignment.End
        ) + fadeIn(slide),
        exit = fadeOut(tween(if (reduce) 0 else 260, delayMillis = if (reduce) 0 else 60)) +
            slideOutHorizontally(
                if (reduce) tween(0) else tween(380, easing = FastOutSlowInEasing)
            ) { full -> if (rtl) -full / 2 else full / 2 } +
            shrinkHorizontally(
                if (reduce) tween(0) else tween(380, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.End
            )
    ) {
        FrameText(
            label,
            style = FrameTheme.typography.label.copy(fontWeight = FontWeight.Bold),
            color = tint,
            maxLines = 1,
            modifier = Modifier.padding(start = 14.dp, end = 2.dp)
        )
    }
}

@Composable
private fun UpdateGlyph(busy: Boolean, kick: IconKick, tint: Color) {
    if (busy) {
        FrameSpinner(size = 18.dp, color = tint, strokeWidth = 2.dp)
    } else {
        Image(
            painterResource(FrameIconsExtra.Update),
            null,
            Modifier.size(20.dp).graphicsLayer {
                translationY = kick.nudge.value
                scaleX = kick.pop.value
                scaleY = kick.pop.value
            },
            colorFilter = ColorFilter.tint(tint)
        )
    }
}

@Composable
private fun BoxScope.UpdateDot(scale: Float) {
    val colors = FrameTheme.colors
    Box(
        Modifier
            .align(Alignment.TopEnd)
            .offset(x = (-3).dp, y = 3.dp)
            .size(11.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(colors.background, CircleShape)
            .padding(1.5.dp)
            .background(colors.error, CircleShape)
    )
}
