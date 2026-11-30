package com.frameout.app.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.frameout.app.billing.RevenueCatSync
import com.frameout.core.pro.ProStrings
import com.frameout.core.util.QualityStrings
import com.frameout.designsystem.a11y.frameClickable
import com.frameout.designsystem.components.FrameFit
import com.frameout.designsystem.components.FrameText
import com.frameout.designsystem.icons.FrameIconsExtra
import com.frameout.designsystem.theme.FrameTheme

@Composable
internal fun DeviceIdRow() {
    val context = LocalContext.current
    val id = remember { RevenueCatSync.appUserId } ?: return
    val colors = FrameTheme.colors
    SettingsCard(Modifier.padding(top = 12.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .frameClickable(onClickLabel = ProStrings.deviceId()) { copyDeviceId(context, id) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsIconTile(FrameIconsExtra.Person)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FrameText(ProStrings.deviceId(), style = rowTitleStyle())
                FrameText(
                    id,
                    style = FrameTheme.typography.monoSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fit = FrameFit.None
                )
            }
            Image(painterResource(FrameIconsExtra.Copy), null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(colors.primary))
        }
    }
}

private fun copyDeviceId(context: Context, id: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(ProStrings.deviceId(), id))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, QualityStrings.liveTextCopied(), Toast.LENGTH_SHORT).show()
    }
}
