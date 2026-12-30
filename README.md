<img src="app/src/main/res/drawable-nodpi/inkpad_launcher.png" alt="Inkpad" width="96">

# Inkpad (`openink-inkpad`)

A customized fork of [**Openink**](https://github.com/Parth-Kinkar/openink) (by Parth Kinkar, based on commit `251d6e5` / v2.24.0) with redesigned layouts, deep theme customization, Markdown notes, stylus audio & battery UI, and a compact local build configuration.

> All core handwriting, PDF annotation, infinite canvas, AI summaries, sync, and note formats come from upstream Openink. Upstream licenses and credits are preserved.

## What I Added on Top of Base Openink

### 1. Theme & Surface Customization Engine
- **Per-theme style overrides** (`ThemeStyle.kt`, `ThemeControls.kt`): customize accent color, tone, backdrop, corner roundness, compact mode, background color, button color, and gradient start/end colors per base theme.
- **Additional themes**: `ZUI`, `ONE_UI_9`, `IPADOS`, `MACOS`, `EDGE`, and `AMOLED` presets with tailored defaults (`Theme.kt`, `ZuiColors.kt`, `EdgeSurface.kt`).
- **Surface transparency controls** (`TransparencyControls.kt`): independent transparency sliders (0–100%) for tools, controls, tabs, panels, and cards.
- **Animated backgrounds & particles** (`BackgroundLight.kt`, `ParticleField.kt`):
  - Motion modes: `Still`, `Drift`, `Tide`, `Orbit` with speed controls and an "everywhere" toggle.
  - Particle effects: `None`, `Rain`, `Bubbles`, `Shapes` (`Mixed`, `Triangles`, `Diamonds`) with configurable density.
- **Custom typography**: bundled `Doto` variable font (`doto_variable.ttf`) with license (`doto_license.txt`).

### 2. Redesigned Note Editor Layouts & Toolbars
- **6 selectable editor layouts** (`NoteDesign.kt`, `NoteStyle.kt`):
  - `Classic` — full corner controls with a separate tool settings bar
  - `Split` — compact corners with a dedicated colour/width strip on the left
  - `Inline` — pen colours embedded directly in the toolbar
  - `Rail` — tools and history along the side
  - `Studio` — full-height sidebar or horizontal toolbar (`StudioRail.kt`) with configurable size
  - `Folio` — wide tabs, centered toolbar, and movable pen tray (`FolioTray.kt`, `FolioGlyph.kt`)
- **Shape & artwork customization**: selectable bar shapes (`Auto`, `Pill`, `Rounded`, `Block`), button shapes (`Auto`, `Circle`, `Tile`, `Flat`), tool artwork styles (`Classic`, `Outline`, `Solid`, `Nibs`, `Folio`), spacing options, and an optional hidden top bar.
- **New interactive controls**:
  - Draggable `FloatingPenBar.kt`
  - Redesigned `InkToolCard.kt`
  - Haptic `ZuiWidthDial.kt` for stroke width adjustments

### 3. Library Layout & Custom Notebook Covers
- **Flexible library layouts** (`LibraryLayout.kt`, `LibraryScreen.kt`, `LibraryParts.kt`).
- **Custom notebook covers** (`CoverArt.kt`, `NotebookCoverDialog.kt`): pick images or customize generated cover art directly from the library.

### 4. Markdown Notes & Read-Only Preview
- **Markdown file management** (`MarkdownFiles.kt`): create and store `.md` notes with safe filename handling.
- **Markdown editor & preview** (`MarkdownScreen.kt`, `MarkdownPreview.kt`): live read-only preview for headings, lists, blockquotes, inline/fenced code, bold/italic, and links (no external image fetches or HTML execution).

### 5. Stylus Audio & Pen Battery Integration
- **Stylus audio engine** (`StylusAudioEngine.kt`): synthesized stylus feedback sounds via `SoundPool`.
- **Pen battery widget** (`PenBattery.kt`): draggable battery indicator with bundled Moto Pen Pro artwork (`moto_pen_pro.png`, `moto_pen_tip.png`).

### 6. Build, Packaging & Rebranding
- Rebranded as **Inkpad** with application ID `io.github.parthkinkar.inkpad`, updated launcher icon (`inkpad_launcher.png`), monochrome icon, and splash/theme resources (legacy artwork moved to `docs/legacy-artwork/`).
- Added **`compact` build type** (`app/build.gradle.kts`): release-minified/shrunk APK signed with the local debug key for easy side-by-side/upgrade installs.
- Added **`isolatedCanvasTests`** Gradle property to append `.canvastest` suffix for running instrumentation tests without overwriting an existing library.
- Upgraded embedded R8 classpath to `com.android.tools:r8:9.1.57` in `settings.gradle.kts` for Kotlin 2.4 metadata compatibility.

### 7. Tests Added
- Unit tests: `MarkdownTest.kt`, `DockAnchorTest.kt`, `ThemeStyleTest.kt`
- Instrumented test: `ImageGestureTest.kt`

## Building

```bash
# Compact, minified locally signed APK
./gradlew :app:assembleCompact

# Debug APK
./gradlew :app:assembleDebug

# Unit tests
./gradlew testReleaseTestUnitTest
```

Requires Android SDK 35 and Android 10+ (API 29) on `arm64-v8a` / `armeabi-v7a`.

## Upstream & Credits
Based on [Parth-Kinkar/openink](https://github.com/Parth-Kinkar/openink) (tracked on the `upstream` remote). Please see the upstream repository for full documentation of base Openink features, privacy policy, and Ko-fi support link.
