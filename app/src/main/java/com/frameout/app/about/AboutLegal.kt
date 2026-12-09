package com.frameout.app.about

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.frameout.app.BuildConfig
import com.frameout.app.settings.openLegalLink
import com.frameout.core.pro.ProStrings
import com.frameout.designsystem.components.FrameText
import com.frameout.designsystem.icons.FrameIconsExtra
import com.frameout.designsystem.theme.FrameShapes
import com.frameout.designsystem.theme.FrameTheme

/** Terms and privacy rows. Each gets its own icon (they used to share one link icon). */
internal fun legalRows(context: Context): List<AboutRowSpec> = buildList {
    if (BuildConfig.TERMS_URL.isNotBlank()) {
        add(AboutRowSpec(FrameIconsExtra.Pdf, ProStrings.terms()) { openLegalLink(context, BuildConfig.TERMS_URL) })
    }
    if (BuildConfig.PRIVACY_URL.isNotBlank()) {
        add(AboutRowSpec(FrameIconsExtra.Lock, ProStrings.privacy()) { openLegalLink(context, BuildConfig.PRIVACY_URL) })
    }
}

@Composable
internal fun AboutCard(title: String, body: String, icon: Int? = null, tint: Color = Color.Unspecified) {
    val colors = FrameTheme.colors
    Column(
        Modifier.fillMaxWidth().aboutGlass(FrameShapes.xl).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (icon != null) {
                Image(
                    painterResource(icon), null, Modifier.size(24.dp),
                    colorFilter = ColorFilter.tint(if (tint == Color.Unspecified) colors.primary else tint)
                )
            }
            FrameText(title, style = FrameTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        }
        FrameText(body, style = FrameTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}
