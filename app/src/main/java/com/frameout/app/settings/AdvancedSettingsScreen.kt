package com.frameout.app.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.frameout.app.BuildConfig
import com.frameout.app.FrameOutApp
import com.frameout.app.PreferredFrameTheme
import com.frameout.core.prefs.AppPrefs
import com.frameout.core.util.DiagLog
import com.frameout.core.util.FrameStrings
import com.frameout.designsystem.components.FrameTopBar
import com.frameout.designsystem.icons.FrameIcons
import com.frameout.designsystem.theme.FrameTheme
import com.frameout.designsystem.theme.frameAmbientGlow

@Composable
fun AdvancedSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = (context.applicationContext as FrameOutApp).container.prefs
    PreferredFrameTheme { AdvancedSettingsContent(context, prefs, onBack) }
}

@Composable
private fun AdvancedSettingsContent(context: Context, prefs: AppPrefs, onBack: () -> Unit) {
    val colors = FrameTheme.colors
    Box(Modifier.fillMaxSize().background(colors.background).frameAmbientGlow(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            FrameTopBar(title = FrameStrings.settingsAdvanced(), onBack = onBack, backContentDescription = FrameStrings.back())
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                SettingsSection(FrameStrings.settingsGroupControls()) {
                    SettingsCard {
                        VolumeNavSettings(prefs)
                        SettingsDivider()
                        TrimGuideSettings(prefs)
                        SettingsDivider()
                        HomeGuideSettings(prefs)
                    }
                }
                SettingsSection(FrameStrings.settingsGroupPrivacy()) {
                    SettingsCard {
                        if (BuildConfig.DEBUG) {
                            DebugShotSettings(prefs)
                            SettingsDivider()
                        }
                        DiagnosticsSettings(context)
                        AdSettings()
                    }
                }
                Spacer(Modifier.navigationBarsPadding().height(24.dp))
            }
        }
    }
}

@Composable
private fun DiagnosticsSettings(context: Context) {
    NavRow(FrameIcons.Share, FrameStrings.exportLog(), hint = FrameStrings.diagHint(), hintLines = 1) {
        runCatching {
            val file = DiagLog.export(context)
            val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            context.startActivity(Intent.createChooser(send, FrameStrings.exportLog()))
        }
    }
}
