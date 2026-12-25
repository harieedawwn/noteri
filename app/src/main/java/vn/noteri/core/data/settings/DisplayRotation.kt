package vn.noteri.core.data.settings

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

/** Screen rotation (Surface.ROTATION_*, 0..3). The pen offset is measured in screen px, so each rotation has its own. */
object DisplayRotation {
    fun now(context: Context): Int = manager(context).getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: 0

    /** Also reports 90° ↔ 270°, which is not a configuration change. */
    fun flow(context: Context): Flow<Int> = callbackFlow {
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(id: Int) = Unit
            override fun onDisplayRemoved(id: Int) = Unit
            override fun onDisplayChanged(id: Int) { if (id == Display.DEFAULT_DISPLAY) trySend(now(context)) }
        }
        val m = manager(context)
        m.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        trySend(now(context))
        awaitClose { m.unregisterDisplayListener(listener) }
    }.conflate().distinctUntilChanged()

    private fun manager(c: Context) = c.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
}
