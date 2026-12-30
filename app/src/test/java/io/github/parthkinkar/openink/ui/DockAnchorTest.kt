package io.github.parthkinkar.openink.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import io.github.parthkinkar.openink.settings.ToolbarPosition
import org.junit.Assert.assertEquals
import org.junit.Test

class DockAnchorTest {
    @Test fun edgeProjectsFloatingPositionsWithoutChangingTheirSavedCoordinates() {
        val floating = DockAnchor(.74f, .36f, false)
        assertEquals(DockAnchor(.74f, 0f, false), floating.onFrame())
        assertEquals(DockAnchor(1f, .36f, true), floating.copy(vertical = true).onFrame())
        assertEquals(FrameEdge.Right, floating.closestBorder().frameEdge())
        assertEquals(FrameEdge.Bottom, floating.copy(y = .9f).closestBorder().frameEdge())
        assertEquals(FrameEdge.Left, floating.copy(x = .01f).closestBorder().frameEdge())
        assertEquals(FrameEdge.TopLeft, DockAnchor(0f, 0f).closestBorder().frameEdge())
        assertEquals(null, floating.frameEdge())
    }

    @org.junit.Test fun batteryDockRestoresDragAndFallsBackToPreset() {
        val position = DockAnchor(.82f, .34f, false)
        assertEquals(position, batteryDock(position.toJson().toString()))
        assertEquals(null, batteryDock(null))
        assertEquals(null, batteryDock("invalid"))
    }

    private val home = DockAnchor(0.5f, 0f)
    private fun drop(x: Float, y: Float) = home.drop(Offset(x, y), IntSize(800, 400), 32f)

    @Test fun restoresPositionAndOrientationFromStorage() {
        for (vertical in listOf(true, false, null)) {
            val saved = DockAnchor(0.37f, 0.64f, vertical)
            assertEquals(saved, DockAnchor.read(org.json.JSONObject(saved.toJson().toString())))
        }
        assertEquals(null, DockAnchor.read(org.json.JSONObject()))
        assertEquals(DockAnchor(0f, 1f), DockAnchor.read(DockAnchor(-1f, 3f).toJson()))
    }

    @Test fun expandedToolbarDocksToClosestEdge() {
        val bounds = IntSize(1400, 800)
        assertEquals(ToolbarPosition.LEFT, nearestEdge(Offset(40f, 210f), bounds))
        assertEquals(ToolbarPosition.RIGHT, nearestEdge(Offset(1390f, 700f), bounds))
        assertEquals(ToolbarPosition.TOP, nearestEdge(Offset(600f, 25f), bounds))
        assertEquals(ToolbarPosition.BOTTOM, nearestEdge(Offset(800f, 820f), bounds))
    }

    @Test fun snapsOnlyNearbyEdges() {
        assertEquals(DockAnchor(0f, 0.5f, true), drop(22f, 200f))
        assertEquals(DockAnchor(1f, 0.5f, true), drop(770f, 200f))
        assertEquals(DockAnchor(0.25f, 0f, false), drop(200f, 32f))
        assertEquals(DockAnchor(0.25f, 1f, false), drop(200f, 392f))
        assertEquals(DockAnchor(0f, 1f, false), drop(-6f, 450f))
    }

    @Test fun rotatesAtEdgesAndKeepsOrientationWhenUndocked() {
        val travel = IntSize(800, 400)
        val side = DockAnchor(0f, 0.5f, true)
        val bottom = side.drop(Offset(400f, 398f), travel, 32f)
        assertEquals(false, bottom.vertical)
        assertEquals(false, bottom.drop(Offset(400f, 200f), travel, 32f).vertical)
        assertEquals(true, bottom.drop(Offset(8f, 200f), travel, 32f).vertical)
        assertEquals(false, side.drop(Offset(0f, 0f), travel, 32f).vertical)
    }

    @Test fun edgeThemeOnlyAttachesSnappedBars() {
        assertEquals(FrameEdge.TopLeft, drop(0f, 0f).frameEdge())
        assertEquals(FrameEdge.BottomRight, drop(780f, 390f).frameEdge())
        assertEquals(FrameEdge.Top, drop(400f, 5f).frameEdge())
        assertEquals(FrameEdge.Bottom, drop(400f, 395f).frameEdge())
        assertEquals(FrameEdge.Left, drop(10f, 200f).frameEdge())
        assertEquals(FrameEdge.Right, drop(798f, 200f).frameEdge())
        assertEquals(null, drop(400f, 200f).frameEdge())
    }

    @Test fun keepsFreePositionInMiddle() {
        assertEquals(DockAnchor(0.75f, 0.25f), drop(600f, 100f))
    }

    @Test fun narrowWindowPreservesBlockedAxis() {
        assertEquals(DockAnchor(0.5f, 0.5f), home.drop(Offset(0f, 20f), IntSize(0, 40), 32f))
    }
}
