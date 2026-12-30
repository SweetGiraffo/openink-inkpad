package io.github.parthkinkar.openink.ui

import android.app.ActivityManager
import android.content.Context
import androidx.core.content.getSystemService
import io.github.parthkinkar.openink.canvas.InkSurfaceView
import io.github.parthkinkar.openink.canvas.PagedCanvasView
import io.github.parthkinkar.openink.sync.OpenNotebooks

/**
 * The notebook that was on screen before this one, kept in memory with its undo steps, so going back
 * to its tab is instant. Only one: each holds all its ink and its PDF pages. It was saved when it
 * was left; sync leaves its files alone while it's kept ([OpenNotebooks.kept]). Main thread only.
 */
class ReadyNotebook(private val context: Context) {

    class Kept(val notebookId: String, val surface: InkSurfaceView, val session: EditorSession, val zoomLocked: Boolean) {
        fun close() { (surface as? PagedCanvasView)?.pdfPages?.close() }
    }

    /** The notebook opening now, while tabs are on (null: the library, or no tabs). */
    var next: () -> String? = { null }
    /** Whether a notebook still has its tab. */
    var hasTab: (String) -> Boolean = { false }
    /** The editor on screen, for "Open beside this one". */
    var split: SplitState? = null

    /** One, and for a moment two: the notebook being left comes in before the one opening is taken out. */
    private val kept = ArrayList<Kept>()

    /** Hands over [notebookId] if it's kept. Sync still leaves it alone until [opened]. */
    fun take(notebookId: String): Kept? = kept.firstOrNull { it.notebookId == notebookId }?.also { kept -= it }

    /** [notebookId] is open in an editor now, on [surface]: a copy kept from before would be out of date. */
    fun opened(notebookId: String, surface: InkSurfaceView) {
        kept.filter { it.notebookId == notebookId && it.surface !== surface }.forEach(::drop)
        OpenNotebooks.kept -= notebookId
    }

    /** Keeps a notebook that is being left, instead of the one kept so far. False: the caller closes it. */
    fun keep(notebook: Kept): Boolean {
        val opening = next()
        val id = notebook.notebookId
        if (opening == null || opening == id || !hasTab(id) || !roomy()) return false
        kept.filter { it.notebookId != opening }.forEach(::drop)
        OpenNotebooks.kept += id
        notebook.surface.trimForBackground()
        kept += notebook
        return true
    }

    fun drop() = kept.toList().forEach(::drop)

    fun drop(notebookId: String) = kept.filter { it.notebookId == notebookId }.forEach(::drop)

    private fun drop(old: Kept) {
        kept -= old
        old.close()
        OpenNotebooks.kept -= old.notebookId
    }

    /** Two big notebooks at once are too much for a tablet that is short of memory. */
    private fun roomy(): Boolean {
        val manager = context.getSystemService<ActivityManager>() ?: return false
        val info = ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
        return !manager.isLowRamDevice && hasRoom(info.availMem, info.threshold)
    }

    companion object {
        /** [free] memory, and the [threshold] where Android starts closing apps, in bytes. */
        fun hasRoom(free: Long, threshold: Long) = free > threshold + 600L * 1024 * 1024
    }
}
