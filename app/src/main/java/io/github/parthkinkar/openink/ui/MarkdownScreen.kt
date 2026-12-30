package io.github.parthkinkar.openink.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.parthkinkar.openink.folder.*
import kotlinx.coroutines.*

@Composable
internal fun MarkdownScreen(close: () -> Unit) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val prefs = remember { context.getSharedPreferences("markdown", Context.MODE_PRIVATE) }
    var folder by remember { mutableStateOf(prefs.getString("folder", null)?.let(Uri::parse)) }
    var requested by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var files by remember { mutableStateOf(emptyList<TreeItem>()) }
    var label by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var id by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var original by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    val dirty = text != original || (id == null && name.isNotBlank())
    val scope = rememberCoroutineScope()
    val c = Oi.colors

    fun <T> perform(work: () -> T, done: (T) -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                done(withContext(Dispatchers.IO) { work() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Could not access the Markdown folder."
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) {
            if (folder == null) close()
        } else {
            try {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                prefs.edit().putString("folder", uri.toString()).apply()
                folder = uri
            } catch (_: SecurityException) {
                error = "Choose a folder that allows reading and writing."
            }
        }
    }
    fun choose() {
        requested = true
        runCatching { picker.launch(folder) }.onFailure { error = "Android could not open the folder picker." }
    }
    fun refresh() {
        val uri = folder ?: return
        perform({ SafTree.label(resolver, uri) to SafTree(resolver, uri).markdownNotes() }) {
            label = it.first
            files = it.second
        }
    }
    LaunchedEffect(folder, editing) {
        if (!editing) {
            files = emptyList()
            label = ""
            if (folder == null && !requested) choose() else refresh()
        }
    }

    fun open(file: TreeItem?, body: String) {
        name = file?.name.orEmpty()
        id = file?.id
        original = body
        text = body
        editing = true
        preview = false
        error = null
    }
    fun back() {
        if (busy) return
        if (!editing) close()
        else if (dirty) discard = true
        else editing = false
    }
    BackHandler { back() }
    if (discard) OiDialog(onDismiss = { discard = false }) {
        DlgTitle("Discard unsaved changes?")
        DlgActions {
            DlgButton("Keep editing", { discard = false }, DlgKind.Secondary)
            DlgButton("Discard", { discard = false; editing = false }, DlgKind.Danger)
        }
    }
    fun save() {
        val uri = folder ?: return
        val body = text
        val title = name
        val current = id
        perform({
            SafTree(resolver, uri).saveMarkdown(current, title, original, body) { doc, bytes ->
                val target = DocumentsContract.buildDocumentUriUsingTree(uri, doc)
                checkNotNull(resolver.openOutputStream(target, "wt")) { "Could not open this file for writing." }
                    .use { it.write(bytes) }
            }
        }) {
            id = it
            if (current == null) name = markdownName(title)
            original = body
        }
    }

    Column(Modifier.fillMaxSize().screenBackground().imePadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 920.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OiIconButton(Sym.ArrowBack, "Back", ::back)
                Column(Modifier.weight(1f)) {
                    Text(if (!editing) "Markdown notes" else if (id == null) "New note" else name,
                        style = OiType.Section, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(when {
                        busy -> "Working…"
                        !editing -> label.ifBlank { "Choose a folder for .md files" }
                        dirty -> "Unsaved changes"
                        id != null -> "Saved"
                        else -> "Markdown"
                    }, style = OiType.Meta, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (editing) {
                    OiIconButton(if (preview) Sym.Edit else Sym.Visibility, if (preview) "Edit" else "Preview", { preview = !preview })
                    OiButton("Save", ::save, enabled = !busy && dirty && name.isNotBlank())
                } else {
                    OiIconButton(Sym.FolderOpen, "Choose Markdown folder", ::choose, enabled = !busy)
                    OiIconButton(Sym.Refresh, "Refresh", ::refresh, enabled = !busy && folder != null)
                    OiButton("New", { open(null, "") }, sym = Sym.Add, enabled = !busy && folder != null && label.isNotEmpty())
                }
            }
            error?.let {
                Text(it, color = c.text, style = OiType.Body)
                if (editing && id != null) OiButton("Save a copy", {
                    name = name.dropLast(3) + " copy"
                    id = null
                    error = null
                }, kind = OiButtonKind.Secondary)
            }
            if (!editing) {
                if (files.isEmpty() && !busy && error == null && folder != null) {
                    Text("No Markdown notes here yet. Tap New to start one.", color = c.textMuted, style = OiType.Body)
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(files, key = { it.id }) { file ->
                        Row(Modifier.fillMaxWidth().background(c.card, RoundedCornerShape(16.dp))
                            .clickable(enabled = !busy) {
                                val uri = folder ?: return@clickable
                                perform({ readMarkdown(SafTree(resolver, uri).read(file.id)) }) { open(file, it) }
                            }.padding(18.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            SymIcon(Sym.TextFields, tint = c.primary)
                            Text(file.name, style = OiType.Label, color = c.text)
                        }
                    }
                }
            } else {
                if (id == null) BasicTextField(name, { name = it }, Modifier.fillMaxWidth().background(c.field, RoundedCornerShape(14.dp)).padding(16.dp),
                    enabled = !busy, singleLine = true, cursorBrush = SolidColor(c.primary), textStyle = OiType.Label.copy(color = c.text),
                    decorationBox = { inner ->
                        Box { if (name.isEmpty()) Text("File name", color = c.textMuted, style = OiType.Label); inner() }
                    })
                val page = Modifier.fillMaxWidth().weight(1f).background(c.card, RoundedCornerShape(20.dp)).padding(20.dp)
                if (preview) {
                    Text(remember(text) { markdownPreview(text) }, modifier = page.verticalScroll(rememberScrollState()),
                        style = OiType.Body.copy(fontSize = 17.sp, lineHeight = 26.sp), color = c.text)
                } else {
                    BasicTextField(text, { text = it }, page, enabled = !busy, cursorBrush = SolidColor(c.primary),
                        textStyle = OiType.Body.copy(fontFamily = FontFamily.Monospace, fontSize = 16.sp, lineHeight = 24.sp, color = c.text),
                        decorationBox = { inner ->
                            Box { if (text.isEmpty()) Text("Write Markdown here…", color = c.textMuted, style = OiType.Body); inner() }
                        })
                }
            }
        }
    }
}
