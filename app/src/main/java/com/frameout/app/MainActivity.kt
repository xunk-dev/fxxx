package com.frameout.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.frameout.app.capture.CaptureShortcut
import com.frameout.app.update.LocalUpdateController
import com.frameout.app.update.UpdateController
import com.frameout.app.update.UpdateHost
import com.frameout.core.backup.BackupFormat
import com.frameout.core.backup.BackupImporter
import kotlinx.coroutines.launch
import com.frameout.engine.work.ExtractNotifications
import com.frameout.engine.work.FgsBudget

class MainActivity : ComponentActivity() {
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted && Build.VERSION.SDK_INT >= 33 && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) openNotificationSettings()
    }
    private var incoming by mutableStateOf<List<Uri>>(emptyList())
    private var captureRequested by mutableStateOf(false)
    private var pendingBackup by mutableStateOf<Uri?>(null)
    private var internalLaunch = false
    private val updates: UpdateController by lazy { UpdateController(this, updateLauncher) { updateBlocked() } }
    private val updateLauncher: ActivityResultLauncher<IntentSenderRequest> = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result: ActivityResult -> updates.onFlowResult(result.resultCode) }

    override fun onResume() {
        super.onResume()
        (application as FrameOutApp).ads.setResumed(true)
        updates.check()
    }

    override fun onPause() {
        (application as FrameOutApp).ads.setResumed(false)
        super.onPause()
    }

    override fun onDestroy() {
        (application as FrameOutApp).ads.detach(this)
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        internalLaunch = false
        FgsBudget.reset(this)
    }

    override fun onStop() {
        super.onStop()
        if (userLeftApp()) com.frameout.app.icon.AppIconSwitcher.applyAndDetach(this, (application as FrameOutApp).container.prefs)
    }

    private fun userLeftApp(): Boolean {
        val screenOn = (getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager).isInteractive
        return screenOn && !internalLaunch && !isChangingConfigurations
    }

    @Suppress("DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        internalLaunch = true
        super.startActivityForResult(intent, requestCode, options)
    }

    @Suppress("DEPRECATION")
    override fun startIntentSenderForResult(
        intent: android.content.IntentSender, requestCode: Int, fillInIntent: Intent?,
        flagsMask: Int, flagsValues: Int, extraFlags: Int, options: Bundle?
    ) {
        internalLaunch = true
        super.startIntentSenderForResult(intent, requestCode, fillInIntent, flagsMask, flagsValues, extraFlags, options)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val app = application as FrameOutApp
        applyStartupTheme(app)
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) com.frameout.app.icon.AppIconSwitcher.healDuplicates(this, app.container.prefs)
        if (Build.VERSION.SDK_INT >= 26) window.colorMode = android.content.pm.ActivityInfo.COLOR_MODE_DEFAULT
        // Edge-to-edge without androidx.activity's enableEdgeToEdge(): that helper calls the APIs Play Console flags on Android 15
        // (Window.setStatusBarColor/setNavigationBarColor, LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES). Bars are transparent and the
        // cutout mode is set in the theme (values*/edge_styles.xml); icon contrast is synced in SyncSystemBars.
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        com.frameout.core.util.LocaleHelper.apply(this, app.container.prefs.language.value)
        if (savedInstanceState == null && !launchedFromHistory(intent)) readIntent(intent)
        app.ads.attach(this)
        setContent {
            val extracting by com.frameout.engine.work.LiveExtractProgress.all.collectAsState()
            val importing by IncomingPrep.busy.collectAsState()
            CompositionLocalProvider(LocalUpdateController provides updates) {
                MainContent(this, app, incoming, captureRequested, { captureRequested = false }, pendingBackup, { uri -> pendingBackup = null; importBackup(uri) }, { pendingBackup = null }, NotifAsk.pending, { NotifAsk.pending = false; requestNotifications(app) }, { NotifAsk.pending = false; app.container.prefs.setNotificationAsked() }) { incoming = emptyList() }
                PreferredFrameTheme { com.frameout.app.billing.PaywallHost(this@MainActivity, app); com.frameout.app.ads.AdsHost(); DebugShotHost(); UpdateHost(updates, extracting.isNotEmpty() || importing || updateBlocked()) }
            }
        }
    }

    private fun updateBlocked(): Boolean {
        val app = application as FrameOutApp
        val prefs = app.container.prefs
        return !prefs.onboardingDone() ||
            (prefs.recoveryPending() && app.container.device.oemFamily != "stock") ||
            NotifAsk.pending || pendingBackup != null || incoming.isNotEmpty() || captureRequested ||
            IncomingPrep.busy.value || com.frameout.engine.work.LiveExtractProgress.all.value.isNotEmpty()
    }

    private fun applyStartupTheme(app: FrameOutApp) {
        val systemDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val dark = when (app.container.prefs.themeMode.value) {
            "Light" -> false
            "System" -> systemDark
            else -> true
        }
        setTheme(if (dark) R.style.Theme_FrameOut_Dark else R.style.Theme_FrameOut_Light)
    }

    @Suppress("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean = VolumeKeys.dispatch(event) || super.dispatchKeyEvent(event)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun launchedFromHistory(intent: Intent): Boolean =
        intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0

    private fun readIntent(intent: Intent) {
        val (backups, media) = IncomingMedia.urisFrom(intent).partition { intent.type == BackupFormat.MIME || IncomingMedia.isBackup(this, it) }
        if (media.isNotEmpty()) incoming = (incoming + media).distinct()
        val open = intent.getLongExtra(ExtractNotifications.EXTRA_OPEN_PROJECT, -1L)
        val trusted = com.frameout.core.util.IntentToken.matches(this, intent.getStringExtra(ExtractNotifications.EXTRA_OPEN_TOKEN))
        if (open >= 0L && trusted) PendingOpen.projectId = open
        intent.removeExtra(ExtractNotifications.EXTRA_OPEN_PROJECT)
        intent.removeExtra(ExtractNotifications.EXTRA_OPEN_TOKEN)
        if (backups.isNotEmpty()) pendingBackup = backups.first()
        if (backups.isNotEmpty() || media.isNotEmpty()) consume(intent)
        if (intent.action == CaptureShortcut.ACTION) {
            captureRequested = true
            intent.action = null
        }
    }

    private fun consume(intent: Intent) {
        intent.action = null
        intent.data = null
        intent.replaceExtras(null as Bundle?)
        intent.clipData = null
    }

    private fun importBackup(uri: Uri) {
        val app = application as FrameOutApp
        app.appScope.launch { app.container.notice.value = BackupImporter(app, app.container).import(uri).message() }
    }

    private fun openNotificationSettings() {
        runCatching {
            startActivity(NotificationSettings.intent(this))
        }
    }

    private fun requestNotifications(app: FrameOutApp) {
        app.container.prefs.setNotificationAsked()
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
