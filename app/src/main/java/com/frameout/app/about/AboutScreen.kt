package com.frameout.app.about

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.frameout.app.PreferredFrameTheme
import com.frameout.app.rating.StoreLauncher
import com.frameout.core.util.FrameStrings
import com.frameout.core.util.ModeStrings
import com.frameout.core.util.RatingStrings
import com.frameout.designsystem.a11y.LocalSystemA11y
import com.frameout.designsystem.components.FrameTopBar
import com.frameout.designsystem.glass.shouldDisableGlass
import com.frameout.designsystem.icons.FrameIcons
import com.frameout.designsystem.icons.FrameIconsExtra
import com.frameout.designsystem.theme.FrameTheme
import kotlinx.coroutines.delay

@Composable
fun AboutScreen(onBack: () -> Unit) {
    PreferredFrameTheme {
        val scroll = rememberScrollState()
        val reduce = LocalSystemA11y.current.reduceMotion
        var showLicenses by rememberSaveable { mutableStateOf(false) }
        var infoName by rememberSaveable { mutableStateOf<String?>(null) }
        val info = infoName?.let { runCatching { AboutInfo.valueOf(it) }.getOrNull() }
        val body = remember { Animatable(if (reduce) 1f else 0f) }
        LaunchedEffect(Unit) {
            if (reduce) return@LaunchedEffect
            delay(420)
            body.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
        LaunchedEffect(showLicenses) { scroll.scrollTo(0) }
        BackHandler(enabled = showLicenses) { showLicenses = false }
        AboutLayout(
            scroll = scroll,
            showLicenses = showLicenses,
            info = info,
            body = body,
            onBack = onBack,
            onShowLicenses = { showLicenses = true },
            onHideLicenses = { showLicenses = false },
            onShowInfo = { infoName = it.name },
            onHideInfo = { infoName = null }
        )
    }
}

@Composable
private fun AboutLayout(
    scroll: ScrollState,
    showLicenses: Boolean,
    info: AboutInfo?,
    body: Animatable<Float, AnimationVector1D>,
    onBack: () -> Unit,
    onShowLicenses: () -> Unit,
    onHideLicenses: () -> Unit,
    onShowInfo: (AboutInfo) -> Unit,
    onHideInfo: () -> Unit
) {
    val colors = FrameTheme.colors
    val context = LocalContext.current
    // Android 12+: blur the page while a sheet is open so the translucent sheet reads as glass.
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !shouldDisableGlass(context, FrameTheme.glassIntensity, LocalSystemA11y.current.reduceTransparency)
    val blurRadius by animateDpAsState(if (info != null && canBlur) 14.dp else 0.dp, tween(240), label = "aboutBlur")
    Box(Modifier.fillMaxSize().background(colors.background), Alignment.TopCenter) {
        if (!showLicenses) Box(Modifier.fillMaxSize().aboutAurora())
        Column(
            Modifier
                .fillMaxHeight()
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
        ) {
            // Fixed: stays in place while the content below scrolls.
            FrameTopBar(
                title = if (showLicenses) ModeStrings.aboutLicensesTitle() else ModeStrings.about(),
                onBack = if (showLicenses) onHideLicenses else onBack,
                backContentDescription = FrameStrings.back()
            )
            Column(Modifier.weight(1f).verticalScroll(scroll)) {
                if (showLicenses) {
                    Column(Modifier.padding(horizontal = 16.dp)) { LicensesPage() }
                    Spacer(Modifier.navigationBarsPadding().height(24.dp))
                } else {
                    AboutHero()
                    AboutBody(body, onShowInfo, onShowLicenses)
                }
            }
        }
        AboutInfoSheet(info, onHideInfo)
    }
}

@Composable
private fun AboutBody(
    body: Animatable<Float, AnimationVector1D>,
    onInfo: (AboutInfo) -> Unit,
    onLicenses: () -> Unit
) {
    val colors = FrameTheme.colors
    val context = LocalContext.current
    val about = buildList {
        add(AboutRowSpec(FrameIconsExtra.Storage, ModeStrings.aboutOfflineTitle(), subtitle = ModeStrings.aboutOfflineSub()) { onInfo(AboutInfo.Privacy) })
        if (com.frameout.app.BuildConfig.PLAY_BILLING) {
            add(AboutRowSpec(FrameIconsExtra.Sparkle, ModeStrings.aboutProTitle(), colors.primary, subtitle = ModeStrings.aboutProSub()) { onInfo(AboutInfo.Pro) })
        }
    }
    val support = buildList {
        add(AboutRowSpec(FrameIcons.Star, RatingStrings.rowTitle()) { StoreLauncher.openStore(context) })
        if (AboutConfig.hasEmail) add(AboutRowSpec(FrameIconsExtra.Mail, ModeStrings.aboutEmailTitle()) { AboutLinks.writeEmail(context) })
        if (AboutConfig.hasYoutube) add(AboutRowSpec(FrameIconsExtra.Youtube, ModeStrings.aboutYoutubeTitle()) { AboutLinks.openYoutube(context) })
    }
    val legal = legalRows(context) + AboutRowSpec(
        FrameIconsExtra.Package, ModeStrings.aboutLicensesTitle(), caption = "Apache 2.0 · OFL 1.1 · LGPL · BSD", onClick = onLicenses
    )
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .padding(top = 18.dp)
            .graphicsLayer {
                alpha = body.value
                translationY = (1f - body.value) * 32.dp.toPx()
            },
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AboutGroup(ModeStrings.aboutGroupAbout(), about)
        AboutGroup(ModeStrings.aboutGroupSupport(), support)
        AboutGroup(ModeStrings.aboutGroupLegal(), legal)
        com.frameout.app.remote.PromoSlot(Modifier.padding(vertical = 4.dp))
        Spacer(Modifier.navigationBarsPadding().height(16.dp))
    }
}

@Composable
private fun LicensesPage() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
        AboutCard(ModeStrings.aboutLicensesTitle(), ModeStrings.aboutLicensesBody(), FrameIconsExtra.Package, FrameTheme.colors.accentC)
        Column { CodecPackLicenseSection() }
    }
}
