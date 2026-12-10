package com.frameout.app.about

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.frameout.core.util.FrameStrings
import com.frameout.core.util.ModeStrings
import com.frameout.designsystem.a11y.LocalSystemA11y
import com.frameout.designsystem.a11y.frameClickable
import com.frameout.designsystem.a11y.screenHeading
import com.frameout.designsystem.components.FrameText
import com.frameout.designsystem.dock.DockCover
import com.frameout.designsystem.glass.shouldDisableGlass
import com.frameout.designsystem.icons.FrameIconsExtra
import com.frameout.designsystem.motion.frameEnter
import com.frameout.designsystem.motion.frameExit
import com.frameout.designsystem.motion.frameFadeIn
import com.frameout.designsystem.motion.frameFadeOut
import com.frameout.designsystem.theme.FrameShapes
import com.frameout.designsystem.theme.FrameTheme
import com.frameout.designsystem.theme.GlassIntensity
import com.frameout.designsystem.theme.frameHairline
import com.frameout.designsystem.theme.frameOnActive

internal enum class AboutInfo { Privacy, Pro }

private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

@Composable
internal fun AboutInfoSheet(info: AboutInfo?, onClose: () -> Unit) {
    val visible = info != null
    var shown by remember { mutableStateOf(info ?: AboutInfo.Privacy) }
    if (info != null) shown = info
    BackHandler(enabled = visible, onBack = onClose)
    DockCover(visible)
    AnimatedVisibility(visible, enter = frameFadeIn(), exit = frameFadeOut()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (FrameTheme.colors.isDark) 0.38f else 0.26f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
        )
    }
    AnimatedVisibility(visible, enter = frameEnter(), exit = frameExit(), modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize(), Alignment.BottomCenter) { SheetBody(shown, onClose) }
    }
}

@Composable
private fun SheetBody(info: AboutInfo, onClose: () -> Unit) {
    val colors = FrameTheme.colors
    val fill = sheetFill()
    val (icon, tint, title, body) = when (info) {
        AboutInfo.Privacy -> SheetContent(FrameIconsExtra.Storage, colors.success, ModeStrings.aboutOfflineTitle(), ModeStrings.aboutOfflineBody())
        AboutInfo.Pro -> SheetContent(FrameIconsExtra.Sparkle, colors.primary, ModeStrings.aboutProTitle(), ModeStrings.aboutProBody())
    }
    Column(
        Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .clip(SheetShape)
            .background(fill)
            .border(1.dp, frameHairline(), SheetShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 10.dp, bottom = 20.dp)
    ) {
        Box(
            Modifier.align(Alignment.CenterHorizontally).size(width = 36.dp, height = 4.dp)
                .background(colors.onSurface.copy(alpha = 0.28f), FrameShapes.pill)
        )
        SheetHeader(icon, tint, title)
        FrameText(body, style = FrameTheme.typography.body, color = colors.onSurface.copy(alpha = 0.82f))
        SheetDoneButton(onClose)
    }
}

@Composable
private fun sheetFill(): Color {
    val colors = FrameTheme.colors
    val context = LocalContext.current
    val intensity = FrameTheme.glassIntensity
    val solid = intensity == GlassIntensity.Off ||
        shouldDisableGlass(context, intensity, LocalSystemA11y.current.reduceTransparency)
    return when {
        solid -> colors.container
        colors.isDark -> colors.container.copy(alpha = 0.66f)
        else -> colors.surface.copy(alpha = 0.74f)
    }
}

@Composable
private fun SheetHeader(icon: Int, tint: Color, title: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(painterResource(icon), null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(tint))
        FrameText(title, style = FrameTheme.typography.title, modifier = Modifier.weight(1f).screenHeading())
    }
}

@Composable
private fun SheetDoneButton(onClose: () -> Unit) {
    Box(
        Modifier
            .padding(top = 22.dp)
            .fillMaxWidth()
            .clip(FrameShapes.lg)
            .background(FrameTheme.colors.primary)
            .frameClickable(onClick = onClose)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        FrameText(FrameStrings.done(), style = FrameTheme.typography.titleSmall, color = frameOnActive(), textAlign = TextAlign.Center)
    }
}

private data class SheetContent(val icon: Int, val tint: Color, val title: String, val body: String)
