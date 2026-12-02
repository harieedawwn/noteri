package vn.noteri.feature.capture

import android.content.Context
import android.content.Intent

/** How other parts of the app (widget, tile) open the capture card. */
object QuickCapture {
    fun intent(c: Context): Intent = Intent(c, QuickCaptureActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
}
