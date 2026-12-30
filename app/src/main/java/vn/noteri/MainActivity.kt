package vn.noteri

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.sound.UiSoundPlayer
import vn.noteri.feature.intro.IntroGate
import vn.noteri.feature.intro.IntroScreen
import vn.noteri.feature.settings.AppPrefs
import vn.noteri.feature.text.IncomingText
import vn.noteri.feature.update.UpdateHost
import vn.noteri.nav.NoteriNavHost

private const val INTRO_FROM_SCALE = 0.96f
/** Longest the intro holds its first frame for the library data. */
private const val INTRO_WAIT_MS = 600L

class MainActivity : ComponentActivity() {
    private val loaded = MutableStateFlow<AppPrefs?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val settings = (application as App).container.settings
        splash.setKeepOnScreenCondition { loaded.value == null }
        val container = (application as App).container
        lifecycleScope.launch {
            container.libraryPrefs.warm()
            val p = settings.current()
            vn.noteri.core.design.DeskArt.warm(resources, vn.noteri.core.data.settings.ThemeRepository.look(p, vn.noteri.core.data.settings.ThemeRepository.systemDark(this@MainActivity)))
            loaded.value = p
        }
        // Edge-to-edge from the first frame, so the intro's centre is the splash icon's centre (no jump at handoff).
        enableEdgeToEdge()
        requestHighestRefreshRate()
        // Reopened from Recents or restored after the process died, Android hands over the old intent again.
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
            if (!takePdf(intent)) takeText(intent)
            takeLink(intent)
        }
        val reduced = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        setContent {
            val prefs by settings.flow.collectAsState(initial = null)
            val firstState by loaded.collectAsState()
            val first = firstState
            if (first != null) {
                val p = prefs ?: first
                val look = vn.noteri.core.data.settings.ThemeRepository.look(p, isSystemInDarkTheme())
                val dark = look.colors.isDark
                SideEffect {
                    val s = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    enableEdgeToEdge(s, s)
                }
                SideEffect { UiSoundPlayer.setEnabled(p.uiSounds); UiSoundPlayer.setMuteInSilent(p.muteInSilent) }
                // Cold start only: the intro plays once per process, never on return from background or rotation.
                var intro by remember { mutableStateOf(!IntroGate.played && first.intro) }
                val reveal = remember { mutableFloatStateOf(if (intro) 0f else 1f) }
                LaunchedEffect(intro) { if (!intro) UiSoundPlayer.load(applicationContext) }
                val ui = remember(p.folderPages, p.dockSize) { vn.noteri.core.design.UiPrefs(p.folderPages, p.dockSize) }
                val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                NoteriTheme(dark = dark, reducedMotion = reduced || p.reduceEffects, look = look) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        vn.noteri.core.design.LocalUiPrefs provides ui,
                        androidx.compose.ui.platform.LocalHapticFeedback provides if (p.haptics) haptic else vn.noteri.core.design.NoHaptics,
                    ) { Box(Modifier.fillMaxSize()) {
                        // The app scales 0.96 → 1 and fades in behind the contracting intro (read in the layer only).
                        Box(Modifier.fillMaxSize().graphicsLayer {
                            val r = reveal.floatValue
                            if (r < 1f) { alpha = r; val s = INTRO_FROM_SCALE + (1f - INTRO_FROM_SCALE) * r; scaleX = s; scaleY = s }
                        }) {
                            NoteriNavHost(onboardingDone = first.onboardingDone, startOn = first.startOn)
                            UpdateHost()
                        }
                        if (intro) IntroScreen(onDone = { intro = false }, reveal = reveal, ready = {
                            withTimeoutOrNull(INTRO_WAIT_MS) { container.library.docs.first(); container.library.folders.first() }
                        })
                    } }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!takePdf(intent)) takeText(intent)
        takeLink(intent)
    }

    /** `noteri://doc/<id>?page=n`, `noteri://folder/<id>`, `noteri://today` from a widget. */
    private fun takeLink(i: Intent?) {
        val u = i?.data ?: return
        if (u.scheme == "noteri") (application as App).container.incomingLink.value = u
    }

    /** A PDF opened or shared from another app becomes a new document (feature/pdf imports it). */
    private fun takePdf(i: Intent?): Boolean {
        val uri = i?.let(::fileOf) ?: return false
        if (i.type != "application/pdf" && contentResolver.getType(uri) != "application/pdf") return false
        (application as App).container.incomingPdf.value = uri
        setIntent(Intent(this, MainActivity::class.java))
        return true
    }

    /** The file an "open with" or a share brings, if any. */
    @Suppress("DEPRECATION")
    private fun fileOf(i: Intent): Uri? = when (i.action) {
        Intent.ACTION_VIEW -> i.data?.takeIf { it.scheme == "content" || it.scheme == "file" }
        Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            else i.getParcelableExtra(Intent.EXTRA_STREAM)
        else -> null
    }

    /** A text file, or text shared as such, becomes a new text document (feature/text imports it). */
    private fun takeText(i: Intent?) {
        i ?: return
        val uri = fileOf(i)
        val shared = if (i.action == Intent.ACTION_SEND) i.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() else null
        (application as App).container.incomingText.value = when {
            uri != null -> IncomingText.OfFile(uri)
            !shared.isNullOrBlank() -> IncomingText.OfText(shared, i.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty())
            else -> return
        }
        setIntent(Intent(this, MainActivity::class.java))
    }

    /** Ask for the highest refresh rate at the current resolution (120Hz panels otherwise stay at 60). */
    @Suppress("DEPRECATION")
    private fun requestHighestRefreshRate() {
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay
        display ?: return
        val cur = display.mode
        val best = display.supportedModes
            .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.also { it.preferredDisplayModeId = best.modeId }
    }
}
