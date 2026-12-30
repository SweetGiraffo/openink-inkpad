package io.github.parthkinkar.openink.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.parthkinkar.openink.settings.LibraryLayout
import io.github.parthkinkar.openink.settings.NoteLayout
import io.github.parthkinkar.openink.settings.NoteDesign
import io.github.parthkinkar.openink.settings.BarShape
import io.github.parthkinkar.openink.settings.ButtonShape
import io.github.parthkinkar.openink.settings.ToolArt
import io.github.parthkinkar.openink.settings.ToolbarPosition
import io.github.parthkinkar.openink.settings.ThemeMode
import io.github.parthkinkar.openink.settings.ThemeStyle
import io.github.parthkinkar.openink.settings.Transparency
import io.github.parthkinkar.openink.settings.BackgroundMotion
import io.github.parthkinkar.openink.settings.BackgroundEffect
import io.github.parthkinkar.openink.settings.ShapeMix
import io.github.parthkinkar.openink.storage.LibraryRepository
import io.github.parthkinkar.openink.model.NotebookMeta
import io.github.parthkinkar.openink.model.PageTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeStyleTest {
    @Test fun zuiStartsStillAndKeepsIndependentTransparency() {
        val mode = ThemeMode.ZUI
        val initial = ThemeStyle.decode(null, mode)
        assertEquals(0, initial.backgroundFor(mode))
        assertEquals(BackgroundMotion.STILL, initial.motion)
        assertEquals(BackgroundEffect.NONE, initial.effect)
        assertEquals(Transparency(30, 30, 30, 20, 0), initial.transparency)
        assertEquals(Color.Black, Zui.palette.bg)
        assertEquals(Color.White, Zui.palette.button)
        assertEquals(Color.Black, Zui.palette.onButton)
        val changed = initial.copy(transparency = Transparency(), buttonColor = 0xffbada55.toInt())
        assertEquals(changed, ThemeStyle.decode(changed.encode(), mode))
        assertEquals(initial, ThemeStyle.decode("invalid", mode))
    }

    @Test fun connectedPenMatchesTabletNameAndClearsOnDisconnect() {
        assertEquals(ConnectedPen(29, true), connectedPen(2, 29, "moto pen pro"))
        assertEquals(ConnectedPen(100, true), connectedPen(2, 100, " Moto Pen Pro "))
        assertEquals(ConnectedPen(0, false), connectedPen(2, 0, null))
        assertEquals(ConnectedPen(40, false), connectedPen(2, 40, "Other stylus"))
        assertEquals(null, connectedPen(0, 29, "moto pen pro"))
    }

    @Test fun penBatteryStartsAtTopCenterAndHasSixPositions() {
        val options = io.github.parthkinkar.openink.settings.PenBatteryAlignment.entries
        val settings = io.github.parthkinkar.openink.settings.AppSettings()
        assertEquals(androidx.compose.ui.Alignment.TopCenter, settings.penBatteryAlignment.anchor(settings.penBatteryBottom))
        assertEquals(6, options.flatMap { listOf(it.anchor(false), it.anchor(true)) }.distinct().size)
    }

    @Test fun penBatteryRequiresConnectedPenAndValidPercentage() {
        for (level in listOf(0, 30, 100)) assertEquals(level, connectedPenLevel(2, level))
        for (level in listOf(-1, 101, 255)) assertEquals(null, connectedPenLevel(2, level))
        for (status in listOf(-1, 0, 1, 3)) assertEquals(null, connectedPenLevel(status, 30))
    }

    @Test fun pillToolbarKeepsStudioPanelCornersAccessible() {
        val pill = NoteDesign(layout = NoteLayout.STUDIO, bar = BarShape.PILL)
        assertEquals(NoteDesign().panelShape, pill.panelShape)
        assertTrue(pill.surfaceShape != pill.panelShape)
    }

    @Test fun studioSizingAndFolioPlacement() {
        assertEquals(34, studioKeySize(360f, 14, false, 5, 1))
        assertEquals(44, studioKeySize(1450f, 10, false, 0, 1))
        val gap = studioGap(818f, 14, false, 1, 1)
        val key = studioKeySize(818f, 14, false, gap, 1)
        assertTrue(key * 23 + 22 + 17 * gap <= 818)
        assertEquals(1, studioGap(960f, 14, false, 1, 1))
        assertEquals(46, studioKeySize(818f, 14, false, 1, 2))
        assertEquals(ToolbarPosition.entries, NoteLayout.FOLIO.positions)
        val custom = NoteDesign(layout = NoteLayout.STUDIO, studioSize = 2, hideTopBar = true, art = ToolArt.FOLIO)
        assertEquals(custom, NoteDesign.decode(custom.encode()))
        assertEquals(1, NoteDesign.decode("{}").studioSize)
    }

    @Test fun noteToolbarRoundTrip() {
        for (layout in NoteLayout.entries) for (art in ToolArt.entries) {
            val style = NoteDesign(layout, BarShape.BLOCK, ButtonShape.TILE, art, 2)
            assertEquals(style, NoteDesign.decode(style.encode()))
        }
        assertEquals(ToolbarPosition.LEFT, NoteLayout.STUDIO.start)
        assertEquals(ToolbarPosition.entries, NoteLayout.STUDIO.positions)
        assertEquals(ToolbarPosition.entries, NoteLayout.RAIL.positions)
        assertEquals(ToolbarPosition.LEFT, NoteLayout.RAIL.start)
        assertEquals(ToolbarPosition.TOP, NoteLayout.INLINE.start)
    }

    @Test fun legacyEditorDefaultsAndUnknownOptions() {
        assertEquals(NoteDesign(), NoteDesign.decode(null))
        assertEquals(NoteDesign(), NoteDesign.decode("invalid"))
        assertEquals(NoteDesign(bar = BarShape.PILL, spacing = 0),
            NoteDesign.decode("""{"layout":"unknown","bar":"PILL","spacing":-4}"""))
    }

    @Test fun libraryLayoutDefaultsToClassicAndRestoresNavigation() {
        assertEquals(LibraryLayout.CLASSIC, LibraryLayout.read(null))
        assertEquals(LibraryLayout.CLASSIC, LibraryLayout.read("unknown"))
        LibraryLayout.entries.forEach { assertEquals(it, LibraryLayout.read(it.name)) }
    }

    @Test fun tabletAndDesktopPresetsKeepIndependentStyles() {
        val tablet = ThemeStyle.decode(null, ThemeMode.IPADOS)
        val desktop = ThemeStyle.decode(null, ThemeMode.MACOS)
        assertEquals(BackgroundMotion.TIDE, tablet.motion)
        assertEquals(2, tablet.backgroundFor(ThemeMode.IPADOS))
        assertTrue(!tablet.compact && desktop.compact)
        assertEquals(BackgroundMotion.STILL, desktop.motion)
        assertEquals(1, desktop.backgroundFor(ThemeMode.MACOS))
        assertTrue(tablet.transparency.tabs > desktop.transparency.tabs)
        for (mode in listOf(ThemeMode.IPADOS, ThemeMode.MACOS)) {
            val preset = ThemeStyle.defaults(mode)
            assertEquals(preset, ThemeStyle.decode("invalid", mode))
            assertEquals(ThemeStyle(), ThemeStyle.decode(ThemeStyle().encode(), mode))
            assertEquals(preset, ThemeStyle.decode(preset.encode(), mode))
        }
    }

    @Test fun oneUi9HasItsOwnDefaultsAndRespectsMotionOff() {
        val mode = ThemeMode.ONE_UI_9
        val initial = ThemeStyle.decode(null, mode)
        assertEquals(BackgroundMotion.DRIFT, initial.motion)
        assertEquals(1, initial.backgroundFor(mode))
        assertEquals(2, initial.corners)
        val edited = initial.copy(motion = BackgroundMotion.STILL, backdrop = 0, corners = 0)
        assertEquals(edited, ThemeStyle.decode(edited.encode(), mode))
        ThemeMode.entries.filter { it !in setOf(mode, ThemeMode.IPADOS, ThemeMode.MACOS, ThemeMode.ZUI) }.forEach {
            assertEquals(ThemeStyle(), ThemeStyle.decode(null, it))
        }
    }

    @Test fun roundTrip() {
        val style = ThemeStyle(0xff87aacc.toInt(), 1, 2, 0, true)
        assertEquals(style, ThemeStyle.decode(style.encode()))
        assertEquals(ThemeStyle(), ThemeStyle.decode(ThemeStyle().encode()))
    }

    @Test fun independentTransparencySettings() {
        val style = ThemeStyle(transparency = Transparency(12, 34, 56, 78, 100))
        assertEquals(style, ThemeStyle.decode(style.encode()))
        assertEquals(Transparency(), ThemeStyle.decode("""{"corners":2}""").transparency)
        val invalid = ThemeStyle.decode("""{"transparency":{"tools":-9,"tabs":120}}""")
        assertEquals(Transparency(tabs = 100), invalid.transparency)
    }

    @Test fun transparencyPreservesColour() {
        val base = Color(0xff456789)
        assertEquals(base, base.translucent(0))
        assertEquals(base.copy(alpha = .65f), base.translucent(35))
        assertEquals(base.copy(alpha = 0f), base.translucent(100))
    }

    @Test fun motionSettingsSurviveRestart() {
        for (motion in BackgroundMotion.entries) {
            val style = ThemeStyle(motion = motion, motionSpeed = 2, everywhere = true, backdrop = 1)
            assertEquals(style, ThemeStyle.decode(style.encode()))
        }
        assertEquals(BackgroundMotion.STILL, ThemeStyle.decode("""{"motion":"unknown"}""").motion)
    }

    @Test fun coverReferencesRoundTrip() {
        fun saved(asset: String?): String? {
            val book = NotebookMeta("book", "Field Notes", null, 1, 2, PageTemplate.BLANK, coverAsset = asset)
            val state = LibraryRepository.State(emptyList(), listOf(book))
            return LibraryRepository.parse(LibraryRepository.toJson(state)).notebooks.single().coverAsset
        }
        val photo = "d822a9f2-9dab-4222-84f1-2ee5ff4eb764.jpg"
        assertEquals(photo, saved(photo))
        assertEquals(null, saved(null))
        assertEquals(null, saved("../" + photo.drop(3)))
    }

    @Test fun particleSettingsAreIndependentOfMotion() {
        for (effect in BackgroundEffect.entries) for (shape in ShapeMix.entries) {
            val style = ThemeStyle(effect = effect, shapes = shape, motion = BackgroundMotion.TIDE, effectDensity = 2)
            assertEquals(style, ThemeStyle.decode(style.encode()))
        }
        assertEquals(BackgroundEffect.NONE, ThemeStyle.decode("""{"motion":"DRIFT"}""").effect)
        assertEquals(2, ThemeStyle.decode("""{"effectDensity":99}""").effectDensity)
    }

    @Test fun particleLoopsAndDensity() {
        for (trips in 1..23) {
            assertEquals(.37f, particleProgress(.37f, 6.2831855f, trips), .00001f)
        }
        for (effect in listOf(BackgroundEffect.RAIN, BackgroundEffect.BUBBLES, BackgroundEffect.SHAPES)) {
            val counts = (0..2).map { particleCount(effect, 960000f, it) }
            assertTrue(counts[0] < counts[1] && counts[1] < counts[2])
            assertTrue(particleCount(effect, Float.MAX_VALUE, 2) <= 350)
        }
        assertEquals(0, particleCount(BackgroundEffect.NONE, 10000f, 2))
    }

    @Test fun defaultsFollowBaseTheme() {
        val style = ThemeStyle.decode("bad data")
        assertEquals(1, style.backgroundFor(ThemeMode.AMOLED))
        assertEquals(2, style.backgroundFor(ThemeMode.EDGE))
        assertEquals(0, style.backgroundFor(ThemeMode.LIGHT))
        assertEquals(0, style.backgroundFor(ThemeMode.NOTHING))
        assertEquals(2, style.copy(backdrop = 2).backgroundFor(ThemeMode.NOTHING))
        assertEquals(0, style.copy(backdrop = 0).backgroundFor(ThemeMode.EDGE))
    }

    @Test fun customColoursPersistAndButtonDoesNotChangeAccent() {
        val style = ThemeStyle(backgroundColor = 0xFF231529.toInt(), buttonColor = 0xFFFFDD66.toInt(),
            gradientStart = 0xFFB85577.toInt(), gradientEnd = 0xFF44BB77.toInt())
        assertEquals(style, ThemeStyle.decode(style.encode()))
        assertEquals(null, ThemeStyle.decode("{}").buttonColor)
        val gray = Color.DarkGray
        val base = OiColors(gray, gray, gray, gray, gray, gray, gray, gray, gray, gray, gray, gray, gray, gray, gray)
        val palette = base.customized(style, true)
        assertEquals(Color(0xFF231529), palette.bg)
        assertEquals(Color(0xFFFFDD66), palette.button)
        assertEquals(Color.Black, palette.onButton)
        assertEquals(palette.button, palette.primarySoft)
        assertEquals(base.customized(style.copy(buttonColor = null), true).primary, palette.primary)
        assertEquals(Color.White, base.customized(style.copy(buttonColor = 0xFF000000.toInt()), true).onButton)
    }

    @Test fun extremeAccentsStayReadable() {
        for (dark in listOf(true, false)) {
            val surface = if (dark) Color(0xFF24252B) else Color(0xFFE9EBF1)
            val base = OiColors(surface, surface, surface, surface, surface, surface, surface, surface,
                surface, surface, surface, surface, surface, surface, surface)
            for (accent in listOf(0xff000000.toInt(), -1, 0xff78ff00.toInt(), 0xff0000ff.toInt())) {
                val palette = base.customized(ThemeStyle(accent = accent), dark)
                fun ratio(a: Color, b: Color): Float {
                    val x = a.luminance()
                    val y = b.luminance()
                    return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
                }
                assertTrue(ratio(palette.primary, palette.field) >= 4.5f)
                assertTrue(ratio(palette.primary, palette.onPrimary) >= 4.5f)
            }
        }
    }
}
