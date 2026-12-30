package vn.noteri.feature.capture

import android.content.Context
import android.content.Intent

/** How other parts of the app (library, widget, tile) open the quick note card. */
object QuickCapture {
    const val EXTRA_DOC = "noteId"
    const val EXTRA_FOLDER = "folderId"

    fun intent(c: Context): Intent = Intent(c, QuickCaptureActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)

    /** The typed note [docId] on top of whatever is on screen. */
    fun open(c: Context, docId: String): Intent = intent(c).setData(android.net.Uri.parse("noteri://note/$docId")).putExtra(EXTRA_DOC, docId)

    /** From inside the app: in its own task, so back returns to the library; new notes go to [folderId] ("" = no folder). */
    fun openFromApp(c: Context, docId: String? = null, folderId: String? = null) = c.startActivity(
        Intent(c, QuickCaptureActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            .putExtra(EXTRA_FOLDER, folderId.orEmpty()).apply { if (docId != null) putExtra(EXTRA_DOC, docId) },
    )
}
