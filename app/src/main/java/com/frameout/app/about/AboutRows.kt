package com.frameout.app.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.frameout.designsystem.a11y.LocalSystemA11y
import com.frameout.designsystem.a11y.frameClickable
import com.frameout.designsystem.components.FrameText
import com.frameout.designsystem.glass.shouldDisableGlass
import com.frameout.designsystem.icons.FrameIconsExtra
import com.frameout.designsystem.theme.FrameShapes
import com.frameout.designsystem.theme.FrameTheme
import com.frameout.designsystem.theme.GlassIntensity
import com.frameout.designsystem.theme.frameHairline

internal class AboutRowSpec(
    val icon: Int,
    val title: String,
    val tint: Color = Color.Unspecified,
    val caption: String? = null,
    val subtitle: String? = null,
    val onClick: () -> Unit
)

/** Translucent card fill. Falls back to a solid container when glass is disabled (power saver, reduce transparency). */
@Composable
internal fun Modifier.aboutGlass(shape: Shape): Modifier {
    val colors = FrameTheme.colors
    val context = LocalContext.current
    val intensity = FrameTheme.glassIntensity
    val solid = intensity == GlassIntensity.Off ||
        shouldDisableGlass(context, intensity, LocalSystemA11y.current.reduceTransparency)
    val fill = when {
        solid -> colors.containerHigh
        colors.isDark -> Color.White.copy(alpha = 0.07f)
        else -> colors.surface.copy(alpha = 0.62f)
    }
    return this.clip(shape).background(fill).border(1.dp, frameHairline(), shape)
}

/** One glass group of rows separated by hairlines. Icons are bare: no badge, no circle. */
@Composable
internal fun AboutGroup(label: String, rows: List<AboutRowSpec>, modifier: Modifier = Modifier) {
    if (rows.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FrameText(label, style = FrameTheme.typography.label, color = FrameTheme.colors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp))
        Column(Modifier.fillMaxWidth().aboutGlass(FrameShapes.xl)) {
            rows.forEachIndexed { index, spec ->
                if (index > 0) AboutRowDivider()
                AboutRow(spec)
            }
        }
    }
}

@Composable
private fun AboutRow(spec: AboutRowSpec) {
    val colors = FrameTheme.colors
    val tint = if (spec.tint == Color.Unspecified) colors.onSurface.copy(alpha = 0.86f) else spec.tint
    Row(
        Modifier
            .fillMaxWidth()
            .frameClickable(onClick = spec.onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = RowPad, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap)
    ) {
        Image(painterResource(spec.icon), null, Modifier.size(IconSize), colorFilter = ColorFilter.tint(tint))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FrameText(spec.title, style = FrameTheme.typography.body)
            spec.subtitle?.let { FrameText(it, style = FrameTheme.typography.label, color = colors.onSurfaceVariant) }
            spec.caption?.let {
                FrameText(
                    it,
                    style = FrameTheme.typography.monoSmall.copy(textDirection = TextDirection.Ltr),
                    color = colors.onSurfaceVariant
                )
            }
        }
        Image(
            painterResource(FrameIconsExtra.Chevron), null, Modifier.size(16.dp),
            colorFilter = ColorFilter.tint(colors.onSurfaceVariant.copy(alpha = 0.75f))
        )
    }
}

@Composable
private fun AboutRowDivider() {
    Box(Modifier.fillMaxWidth().padding(start = RowPad + IconSize + RowGap).height(1.dp).background(frameHairline()))
}

private val RowPad = 18.dp
private val RowGap = 14.dp
private val IconSize = 22.dp
