package io.github.parthkinkar.openink.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.OpeninkApp
import io.github.parthkinkar.openink.canvas.PagedCanvasView
import io.github.parthkinkar.openink.model.NotebookMeta
import io.github.parthkinkar.openink.storage.DiskDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun NotebookCoverDialog(notebook: NotebookMeta, onDismiss: () -> Unit, pages: PagedCanvasView? = null) {
    val app = LocalContext.current.applicationContext as OpeninkApp
    val scope = rememberCoroutineScope()
    val c = Oi.colors
    var title by remember { mutableStateOf(notebook.title) }
    var art by remember { mutableStateOf(CoverArt.CLOTH) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var insert by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            error = null
            try {
                photo = withContext(Dispatchers.IO) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.contentResolver, uri)) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val side = maxOf(info.size.width, info.size.height)
                        if (side > 1920) decoder.setTargetSize(
                            (info.size.width * 1920f / side).toInt().coerceAtLeast(1),
                            (info.size.height * 1920f / side).toInt().coerceAtLeast(1))
                    }
                }
                title = ""
            } catch (_: Exception) {
                error = "Couldn’t open that picture. Try another one."
            } finally { busy = false }
        }
    }
    fun save() {
        if (busy) return
        busy = true
        error = null
        val image = photo
        val design = art
        val caption = title
        scope.launch {
            try {
                val asset = withContext(DiskDispatcher) {
                    val bitmap = renderCover(design, caption, image, 1200)
                    try { app.notebookStore.addPicture(notebook.id, bitmap).name } finally { bitmap.recycle() }
                }
                app.library.setCover(notebook.id, asset)
                if (insert) pages?.insertCover(asset)
                onDismiss()
            } catch (_: Exception) {
                error = "Couldn’t save the cover. Check available storage."
            } finally { busy = false }
        }
    }
    OiDialog(onDismiss = { if (!busy) onDismiss() }, width = 510.dp, gap = 12.dp) {
        OiDialogTitle("Notebook cover")
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                val preview = remember(art, title, photo) { renderCover(art, title, photo, 300).asImageBitmap() }
                Image(preview, "Cover preview", modifier = Modifier.weight(1f).aspectRatio(.75f).clip(RoundedCornerShape(8.dp)))
                Column(Modifier.weight(1.7f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoverArt.entries.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { option ->
                                val sample = remember(option) { renderCover(option, "", null, 150).asImageBitmap() }
                                val shape = RoundedCornerShape(6.dp)
                                val selected = art == option && photo == null
                                Image(sample, option.label, modifier = Modifier.weight(1f).aspectRatio(.75f)
                                    .clip(shape).clickable(enabled = !busy) { art = option; photo = null; error = null }
                                    .then(if (selected) Modifier.border(3.dp, c.primary, shape) else Modifier))
                            }
                        }
                    }
                    Text(if (photo != null) "Custom photo" else art.label, style = OiType.Meta, color = c.textMuted)
                }
            }
            OiButton("Choose photo", { pick.launch("image/*") }, kind = OiButtonKind.Secondary,
                enabled = !busy, sym = Sym.AddPhotoAlternate)
            OutlinedTextField(value = title, onValueChange = { title = it.take(100) }, enabled = !busy,
                label = { Text("Cover title (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (pages != null) {
                SettingsSwitchRow("Also insert as page 1", "Adds a page before your notes. Undo removes the inserted page.",
                    insert, { insert = it }, enabled = !busy)
            } else Text("Changes the library cover only.", style = OiType.Meta, color = c.textMuted)
            notebook.coverAsset?.let { current ->
                if (pages != null && File(app.notebookStore.assetsDir(notebook.id), current).isFile) {
                    Text("Insert saved cover as page 1", color = c.primary, style = OiType.Button,
                        modifier = Modifier.clickable(enabled = !busy) { pages.insertCover(current); onDismiss() }.padding(vertical = 8.dp))
                }
                Text("Use notebook preview instead", color = c.primary, style = OiType.Button,
                    modifier = Modifier.clickable(enabled = !busy) { app.library.setCover(notebook.id, null); onDismiss() }.padding(vertical = 8.dp))
            }
            error?.let { Text(it, color = c.danger, style = OiType.Body) }
        }
        OiDialogActions {
            OiButton("Cancel", onDismiss, kind = OiButtonKind.Text, enabled = !busy)
            OiButton(if (busy) "Working…" else "Save cover", ::save, enabled = !busy)
        }
    }
}
