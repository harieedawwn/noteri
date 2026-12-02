package vn.noteri.feature.capture

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.noteri.R
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.widget.WidgetTheme
import vn.noteri.widget.container

/**
 * "Ghi nhanh": a translucent card with a small ink page over whatever is on screen. Own task, so the full app is not
 * launched; the note lands in the "Ghi nhanh" folder. Started by the widget, the launcher shortcut and the quick tile.
 */
class QuickCaptureActivity : ComponentActivity() {
    private lateinit var session: CaptureSession

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = container
        val store = CaptureStore(c.db, c.library, c.pages, getString(R.string.capture_folder))
        session = CaptureSession(store::save, lifecycleScope)
        setContent {
            WidgetTheme(this) {
                val ink by c.inkPrefs.flow.collectAsState(InkSettings())
                CaptureScreen(session, ink, onDone = ::finishCapture)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Never lose ink: write now, even if the system is about to kill the process.
        lifecycleScope.launch { withContext(NonCancellable) { session.saveNow() } }
    }

    private fun finishCapture() {
        lifecycleScope.launch { withContext(NonCancellable) { session.saveNow() }; finish() }
    }

    override fun finish() { super.finish(); overridePendingTransition(0, 0) }
}
