package io.github.parthkinkar.openink.canvas

import android.os.SystemClock
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import io.github.parthkinkar.openink.model.ImageElement
import io.github.parthkinkar.openink.model.Page
import io.github.parthkinkar.openink.model.PageStyle
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.FutureTask

/** Real MotionEvents, disposable in-memory documents. No photo permission or library access. */
class ImageGestureTest {
    private val device = InstrumentationRegistry.getInstrumentation()
    private fun displayContext() = device.targetContext.run {
        createDisplayContext(getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY))
    }

    private fun onMain(block: () -> Unit) {
        val task = FutureTask(block, Unit)
        device.runOnMainSync(task)
        task.get()
    }

    private fun InkSurfaceView.prepare() {
        layout(0, 0, 1800, 1400)
        brush = Brushes.create(Tool.PEN, android.graphics.Color.BLACK, 1f)
        tool = Tool.LASSO
        stylusOnly = true
        zoomLocked = true
        val (x, y) = visibleCenterAndSize()
        insertElement(ImageElement("picture", 0f, 0f, 160f, 100f, 0f, "sample.png"), x, y)
    }

    private fun InkSurfaceView.drag(x: Float, y: Float, dx: Float, dy: Float,
                                    cancel: Boolean = false, quick: Boolean = false, pen: Boolean = false) {
        val start = SystemClock.uptimeMillis()
        val pointer = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = if (pen) MotionEvent.TOOL_TYPE_STYLUS else MotionEvent.TOOL_TYPE_FINGER
        }
        fun send(action: Int, fraction: Float) {
            val p = MotionEvent.PointerCoords().also {
                it.x = x + dx * fraction
                it.y = y + dy * fraction
                it.pressure = 1f
                it.touchMajor = 10f
            }
            val source = if (pen) InputDevice.SOURCE_STYLUS else InputDevice.SOURCE_TOUCHSCREEN
            val event = MotionEvent.obtain(start, start + (fraction * 80).toLong(), action, 1,
                arrayOf(pointer), arrayOf(p), 0, 0, 1f, 1f, 0, 0, source, 0)
            try { assertTrue(dispatchTouchEvent(event)) } finally { event.recycle() }
        }
        send(MotionEvent.ACTION_DOWN, 0f)
        if (!quick) send(MotionEvent.ACTION_MOVE, .5f)
        send(if (cancel) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP, 1f)
    }

    private fun InkSurfaceView.checkImage() {
        prepare()
        val initial = selectionScreenRect()!!
        drag(initial.centerX(), initial.centerY(), 96f, 60f)
        val moved = selectionScreenRect()!!
        assertEquals(initial.left + 96f, moved.left, .1f)
        assertEquals(initial.top + 60f, moved.top, .1f)
        val pad = resources.displayMetrics.density * 8f
        drag(moved.right + pad, moved.bottom + pad, 120f, 80f)
        val resized = selectionScreenRect()!!
        assertTrue(resized.width() > moved.width() + 80f)
        assertEquals(moved.left, resized.left, .1f)
        assertEquals(moved.top, resized.top, .1f)
        assertEquals(1.6f, resized.width() / resized.height(), .001f)
        val image = selectedImage()!!
        drag(resized.centerX(), resized.centerY(), 120f, -80f, cancel = true)
        assertEquals(image, selectedImage())
        drag(resized.centerX(), resized.centerY(), -80f, 0f, quick = true)
        assertEquals(resized.left - 80f, selectionScreenRect()!!.left, .1f)
        val beforePan = selectedImage()
        drag(250f, 300f, -80f, -60f)
        assertEquals(beforePan, selectedImage())
        val rect = selectionScreenRect()!!
        drag(rect.centerX(), rect.centerY(), 72f, 0f, pen = true)
        assertEquals(rect.left + 72f, selectionScreenRect()!!.left, .1f)
    }

    @Test fun pagedMoveResizeAndUndo() = onMain {
        val view = PagedCanvasView(displayContext())
        view.setPages(listOf(PagedCanvasView.PageState(Page("page", PageStyle()), mutableListOf())))
        view.checkImage()
        val edited = view.selectedImage()
        view.undo()
        assertNotEquals(edited, view.elementsOf("page")!!.single())
        view.redo()
        assertEquals(edited, view.elementsOf("page")!!.single())
    }

    @Test fun infiniteMoveAndResize() = onMain {
        val view = InfiniteCanvasView(displayContext())
        view.setContent(PageStyle(), emptyMap())
        view.checkImage()
    }
}
