package io.github.parthkinkar.openink.storage

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import io.github.parthkinkar.openink.canvas.PdfPageSource
import io.github.parthkinkar.openink.export.PdfExporter
import io.github.parthkinkar.openink.model.PageStyle
import io.github.parthkinkar.openink.model.PaperSize
import io.github.parthkinkar.openink.model.PdfBackground
import io.github.parthkinkar.openink.model.newId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Something the user can be told in the words of [message]. */
class TemplateException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** What a template of the user's own was made from. */
enum class OwnKind { SETTINGS, PICTURE, PDF, PAGE }

/**
 * A page template the user made. [OwnKind.SETTINGS]: just a [style]. The others also have a
 * background: page [pdfPage] of the PDF file `<id>.pdf`, which never changes (a changed template
 * is a new one), so notebooks can keep a copy under the template's name.
 */
data class OwnTemplate(
    val id: String,
    val name: String,
    val kind: OwnKind,
    /** With a background: [PageStyle.own] is [id], and the size is the background's. */
    val style: PageStyle,
    val pdfPage: Int = 0,
    val createdAt: Long = 0,
    /** When it was made or last renamed: the newer one wins between two tablets. */
    val changedAt: Long = createdAt,
) {
    val hasBackground get() = kind != OwnKind.SETTINGS
}

/**
 * "My templates": `files/templates/templates.json` and the backgrounds beside it. Synced through
 * Drive. The list is changed on the main thread and written on the disk thread; files are complete
 * before their template is in the list.
 */
class TemplateStore(private val dir: File, private val scope: CoroutineScope) {
    data class State(val templates: List<OwnTemplate> = emptyList(), val deleted: Map<String, Long> = emptyMap(), val rev: Long = 0) {
        fun get(id: String) = templates.firstOrNull { it.id == id }
    }

    private val index = File(dir, "templates.json")
    private val _state = MutableStateFlow(runCatching { if (index.exists()) parse(JSONObject(index.readText())) else State() }.getOrElse { State() })
    val state: StateFlow<State> = _state.asStateFlow()

    /** After a local change (asks for a sync). */
    var onChanged: () -> Unit = {}

    fun file(id: String) = File(dir, "$id.pdf")

    /** Can be used now: its background is on this tablet (Drive may still be bringing it). */
    fun ready(t: OwnTemplate) = !t.hasBackground || file(t.id).exists()

    // ---- The list ----------------------------------------------------------------------------

    private fun change(edit: (State) -> State) {
        val s = _state.value
        _state.value = edit(s).copy(rev = s.rev + 1)
        persist()
    }

    private fun persist() {
        val s = _state.value
        scope.launch(DiskDispatcher) { dir.mkdirs(); writeAtomically(index) { it.write(toJson(s).put("rev", s.rev).toString().toByteArray()) } }
    }

    private fun add(t: OwnTemplate): OwnTemplate {
        change { it.copy(templates = it.templates + t) }
        onChanged()
        return t
    }

    fun rename(id: String, name: String) {
        change { s -> s.copy(templates = s.templates.map { if (it.id == id) it.copy(name = name, changedAt = System.currentTimeMillis()) else it }) }
        onChanged()
    }

    /** Pages that use it keep their own copy of the background. */
    fun delete(id: String) {
        change { s -> s.copy(templates = s.templates.filter { it.id != id }, deleted = s.deleted + (id to System.currentTimeMillis())) }
        scope.launch(DiskDispatcher) { file(id).delete() }
        onChanged()
    }

    /** Takes in another tablet's list. */
    fun merge(remote: State) {
        val local = _state.value
        val merged = merged(local, remote)
        if (merged.templates == local.templates && merged.deleted == local.deleted) return
        change { merged }
        val gone = local.templates.map { it.id } - merged.templates.map { it.id }.toSet()
        if (gone.isNotEmpty()) scope.launch(DiskDispatcher) { gone.forEach { file(it).delete() } }
    }

    private val _arrivals = MutableStateFlow(0)
    /** Counts backgrounds that arrived from Drive: [ready] may answer differently now. */
    val arrivals: StateFlow<Int> = _arrivals.asStateFlow()
    fun arrived() { _arrivals.value++ }

    // ---- Using one ---------------------------------------------------------------------------

    /**
     * The background for pages with [style], copied into the notebook's [assets] folder if it isn't
     * there yet; null without one, or when the template is gone. Not for the main thread.
     */
    fun place(style: PageStyle, assets: File): PdfBackground? {
        val t = _state.value.get(style.own)?.takeIf { it.hasBackground } ?: return null
        val source = file(t.id).takeIf { it.exists() } ?: return null
        val bg = PdfBackground.ofTemplate(t.id, t.pdfPage)
        val target = File(assets, bg.asset)
        if (!target.exists()) {
            assets.mkdirs()
            writeAtomically(target) { out -> source.inputStream().use { it.copyTo(out) } }
        }
        return bg
    }

    // ---- Making one --------------------------------------------------------------------------

    /** The pattern, colours, lines and size in [style]. */
    fun fromStyle(name: String, style: PageStyle): OwnTemplate =
        add(OwnTemplate(newId(), name, OwnKind.SETTINGS, style.withoutOwn(), createdAt = System.currentTimeMillis()))

    /** A picture fills the page, which gets its shape (its short side is as long as A4's). */
    suspend fun fromPicture(name: String, picture: ImageDecoder.Source): OwnTemplate = make(name, OwnKind.PICTURE) { target ->
        val decoded = ImageDecoder.decodeBitmap(picture) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > MAX_PX) {
                val f = MAX_PX.toFloat() / longest
                decoder.setTargetSize((info.size.width * f).toInt().coerceAtLeast(1), (info.size.height * f).toInt().coerceAtLeast(1))
            }
        }
        val short = minOf(decoded.width, decoded.height)
        // A very long strip would make a page nobody can write on.
        val scale = minOf(PaperSize.A4.width / short, MAX_PT / maxOf(decoded.width, decoded.height))
        val w = (decoded.width * scale).coerceAtLeast(MIN_PT)
        val h = (decoded.height * scale).coerceAtLeast(MIN_PT)
        writePicture(decoded, w, h, target)
        0
    }

    /** Page [page] of a PDF. A small file is kept as it is (sharp at any zoom), of a big one only a picture of the page. */
    suspend fun fromPdf(name: String, pdf: File, page: Int): OwnTemplate = make(name, OwnKind.PDF) { target ->
        if (pdf.length() <= KEEP_PDF_BYTES) {
            pdf.copyTo(target, overwrite = true)
            return@make page
        }
        val size = pageSize(pdf, page)
        val bitmap = PdfPageSource(pdf.parentFile!!).use { it.render(PdfBackground(pdf.name, page), MAX_PX / maxOf(size.first, size.second)) }
            ?: throw TemplateException("The page can't be read.")
        writePicture(bitmap, size.first, size.second, target)
        0
    }

    /** A page of a notebook, as saved on disk: its paper, ink and objects become the background. */
    suspend fun fromPage(name: String, notebooks: NotebookStore, notebookId: String, pageId: String): OwnTemplate = make(name, OwnKind.PAGE) { target ->
        withContext(DiskDispatcher) {
            target.outputStream().buffered().use { PdfExporter.export(notebooks, notebookId, PdfExporter.Options(pageIds = setOf(pageId)), it) }
        }
        0
    }

    private suspend fun make(name: String, kind: OwnKind, write: suspend (File) -> Int): OwnTemplate {
        val id = newId()
        val made = withContext(Dispatchers.IO) {
            dir.mkdirs()
            val part = File(dir, "$id.part")
            try {
                val page = write(part)
                val (w, h) = pageSize(part, page)
                if (!part.renameTo(file(id))) throw TemplateException("Can't save the template.")
                OwnTemplate(id, name, kind, PageStyle(customWidth = w, customHeight = h, own = id), page, System.currentTimeMillis())
            } finally {
                part.delete()
            }
        }
        return add(made)
    }

    private fun writePicture(bitmap: Bitmap, width: Float, height: Float, target: File) {
        val flat = if (!bitmap.hasAlpha()) bitmap else Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also {
            Canvas(it).apply { drawColor(Color.WHITE); drawBitmap(bitmap, 0f, 0f, null) }
        }
        val jpeg = ByteArrayOutputStream().also { flat.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        target.outputStream().buffered().use { JpegPdf.write(jpeg, flat.width, flat.height, width, height, it) }
        if (flat !== bitmap) flat.recycle()
        bitmap.recycle()
    }

    // ---- Sharing -----------------------------------------------------------------------------

    /** Writes [t] as a file to give away (see [open]). */
    suspend fun share(t: OwnTemplate, to: File) = withContext(Dispatchers.IO) {
        to.outputStream().buffered().use { out -> pack(t, if (t.hasBackground) file(t.id) else null, out) }
    }

    /** Adds the template in a file made by [share]. Throws [TemplateException] when it isn't one. */
    suspend fun open(input: InputStream): OwnTemplate {
        val id = newId()
        val opened = withContext(Dispatchers.IO) {
            dir.mkdirs()
            val part = File(dir, "$id.part")
            try {
                val t = unpack(input, part)
                if (t.hasBackground) {
                    // The size is the PDF's, whatever the file says; this also checks that it can be read.
                    val (w, h) = try { pageSize(part, t.pdfPage) } catch (e: Exception) { throw TemplateException("The template's background can't be read.", e) }
                    if (!part.renameTo(file(id))) throw TemplateException("Can't save the template.")
                    t.copy(id = id, style = t.style.copy(own = id, customWidth = w, customHeight = h))
                } else t.copy(id = id, style = t.style.withoutOwn())
            } finally {
                part.delete()
            }
        }
        val now = System.currentTimeMillis()
        return add(opened.copy(createdAt = now, changedAt = now))
    }

    companion object {
        const val FILE_ENDING = ".openink-template"
        private const val FORMAT = 1
        private const val MAX_PX = 2800
        private const val MIN_PT = 142f // 50 mm, the smallest custom page
        private const val MAX_PT = 1700f // 600 mm, the largest
        private const val KEEP_PDF_BYTES = 3_000_000L
        private const val MAX_FILE_BYTES = 200_000_000L
        private val ID = Regex("[A-Za-z0-9-]{1,64}")

        /** Width and height of a page, in points. Throws when the PDF or the page can't be read. */
        fun pageSize(pdf: File, page: Int): Pair<Float, Float> = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { r -> r.openPage(page).use { it.width.toFloat() to it.height.toFloat() } }
        }

        fun merged(local: State, remote: State): State {
            val deleted = HashMap(local.deleted)
            for ((id, at) in remote.deleted) deleted[id] = maxOf(at, deleted[id] ?: 0)
            val byId = LinkedHashMap<String, OwnTemplate>()
            for (t in local.templates + remote.templates) if ((byId[t.id]?.changedAt ?: -1) < t.changedAt) byId[t.id] = t
            // Ids are never used again, so deleted stays deleted, also after a rename elsewhere.
            return State(byId.values.filter { it.id !in deleted }.sortedWith(compareBy({ it.createdAt }, { it.id })), deleted, local.rev)
        }

        private fun toJson(t: OwnTemplate): JSONObject = JSONObject().put("id", t.id).put("name", t.name).put("kind", t.kind.name)
            .put("page", t.pdfPage).put("createdAt", t.createdAt).put("changedAt", t.changedAt)
            .put("style", PageStyleJson.write(t.style, JSONObject()))

        private fun template(o: JSONObject): OwnTemplate? {
            // A kind from a newer version: not shown here.
            val kind = OwnKind.entries.firstOrNull { it.name == o.optString("kind") } ?: return null
            val id = o.optString("id").takeIf(ID::matches) ?: return null
            val style = PageStyleJson.read(o.optJSONObject("style") ?: JSONObject())
            return OwnTemplate(
                id, o.optString("name").take(80).ifBlank { "Template" }, kind,
                style.copy(own = if (kind == OwnKind.SETTINGS) "" else id), o.optInt("page").coerceAtLeast(0), o.optLong("createdAt"), o.optLong("changedAt"),
            )
        }

        fun toJson(s: State): JSONObject = JSONObject().put("version", 1)
            .put("templates", org.json.JSONArray(s.templates.map(::toJson)))
            .put("deleted", JSONObject().apply { for ((id, at) in s.deleted.toSortedMap()) put(id, at) })

        fun parse(o: JSONObject): State {
            val all = o.optJSONArray("templates")
            val deleted = o.optJSONObject("deleted")
            return State(
                (0 until (all?.length() ?: 0)).mapNotNull { template(all!!.getJSONObject(it)) },
                deleted?.keys()?.asSequence()?.associateWith { deleted.getLong(it) }.orEmpty(), o.optLong("rev"),
            )
        }

        /** The shared file: a zip of `template.json` and `background.pdf`. */
        fun pack(t: OwnTemplate, background: File?, out: OutputStream) = ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("template.json"))
            zip.write(JSONObject().put("openinkTemplate", FORMAT).put("template", toJson(t)).toString().toByteArray())
            if (background != null) {
                zip.putNextEntry(ZipEntry("background.pdf"))
                background.inputStream().use { it.copyTo(zip) }
            }
        }

        /** Reads what [pack] wrote; the background goes to [background]. */
        fun unpack(input: InputStream, background: File): OwnTemplate {
            var found: OwnTemplate? = null
            var hasPdf = false
            fun copy(from: InputStream, to: OutputStream, most: Long) {
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = from.read(buffer)
                    if (n < 0) return
                    total += n
                    if (total > most) throw TemplateException("The file is too big for a template.")
                    to.write(buffer, 0, n)
                }
            }
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    when (entry.name) {
                        "template.json" -> {
                            val o = try {
                                JSONObject(ByteArrayOutputStream().also { copy(zip, it, 1_000_000) }.toString("UTF-8"))
                            } catch (e: org.json.JSONException) {
                                throw TemplateException("This isn't an Inkpad template.", e)
                            }
                            if (o.optInt("openinkTemplate") > FORMAT) throw TemplateException("A newer version of Inkpad made this template. Update Inkpad, then open it again.")
                            found = o.optJSONObject("template")?.let(::template)
                        }
                        "background.pdf" -> { background.outputStream().use { copy(zip, it, MAX_FILE_BYTES) }; hasPdf = true }
                    }
                }
            }
            val t = found ?: throw TemplateException("This isn't an Inkpad template.")
            if (t.hasBackground && !hasPdf) throw TemplateException("The template's background is missing.")
            return t
        }
    }
}
