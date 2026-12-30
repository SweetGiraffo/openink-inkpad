package io.github.parthkinkar.openink.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.parthkinkar.openink.OpeninkApp
import io.github.parthkinkar.openink.help.Feature
import io.github.parthkinkar.openink.help.FeatureSearch
import io.github.parthkinkar.openink.help.Features
import io.github.parthkinkar.openink.help.Feedback
import io.github.parthkinkar.openink.help.Place
import io.github.parthkinkar.openink.help.Topic

/*
 * "Find a feature": the list of what Inkpad can do (help/Features.kt), searched by everyday words.
 * A row on the library's search, a side panel in a notebook, a dialog from Settings.
 */

private fun Topic.sym(): String = when (this) {
    Topic.WRITING -> Sym.InkPen
    Topic.SELECT -> Sym.LassoSelect
    Topic.OBJECTS -> Sym.TextFields
    Topic.PAGES -> Sym.Description
    Topic.PDF -> Sym.PictureAsPdf
    Topic.VIEW -> Sym.Visibility
    Topic.SEARCH -> Sym.Hub
    Topic.STUDY -> Sym.Timer
    Topic.LIBRARY -> Sym.Folder
    Topic.SAFE -> Sym.Settings
}

/** The field, the results (or everything by topic), and "Request a feature" under them. */
@Composable
private fun FeatureFinder(
    query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier,
    /** The feature whose explanation is unfolded (it has no place to show). */
    opened: String? = null,
    /** Space beside the list; a dialog has its own. */
    side: Dp = 16.dp,
    onPick: (Feature) -> Unit,
) {
    val c = Oi.colors
    val focusManager = LocalFocusManager.current
    val result = remember(query) { FeatureSearch.find(query) }
    val blank = query.isBlank()
    val none = !blank && result.found.isEmpty()
    var topicName by rememberSaveable { mutableStateOf<String?>(null) }
    val topic = topicName?.let(Topic::valueOf)
    var requesting by remember { mutableStateOf(false) }
    val scroll = rememberLazyListState()
    LaunchedEffect(query, topicName) { scroll.scrollToItem(0) }
    fun pick(f: Feature) { focusManager.clearFocus(); onPick(f) }

    fun LazyListScope.request() {
        item("request") {
            Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (none) "Not in the list?" else "Not what you're looking for?", style = OiType.Body, color = c.textMuted)
                OiButton("Request a feature", { focusManager.clearFocus(); requesting = true }, kind = OiButtonKind.Secondary, sym = Sym.Add)
            }
        }
    }

    Column(modifier) {
        OiSearchField(query, onQuery, "What do you want to do?", Modifier.fillMaxWidth().padding(horizontal = side))
        LazyColumn(
            Modifier.weight(1f), scroll,
            contentPadding = PaddingValues(start = side, end = side, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (none) item("none") {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Nothing found for “${query.trim()}”", style = OiType.LabelStrong, color = c.text)
                    Text("Inkpad may call it something else. Try another word, or look through the topics.", style = OiType.Body, color = c.textMuted)
                }
            }
            if (!blank) items(result.found, key = { it.id }) { f -> FeatureRow(f, f.id == opened) { pick(f) } }
            if (none && result.closest.isNotEmpty()) {
                item("closest") { ListLabel("Closest matches") }
                items(result.closest, key = { it.id }) { f -> FeatureRow(f, f.id == opened) { pick(f) } }
            }
            // Right under "nothing found", not below the whole list.
            if (none) request()
            if (blank || none) {
                item("topics") {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Topic.entries.forEach { t -> OiChip(t.label, t == topic, { topicName = if (t == topic) null else t.name }) }
                    }
                }
                for (t in Topic.entries) if (topic == null || t == topic) {
                    item("t:" + t.name) { ListLabel(t.label) }
                    items(Features.all.filter { it.topic == t && it !in result.closest }, key = { it.id }) { f -> FeatureRow(f, f.id == opened) { pick(f) } }
                }
            }
            if (!none) request()
        }
    }
    if (requesting) FeedbackDialog(Feedback.Kind.FEATURE, query) { requesting = false }
}

@Composable
private fun ListLabel(text: String) =
    Text(text.uppercase(), style = OiType.Caps, color = Oi.colors.textFaint, modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp))

/** A feature: what it's called and where it is. [open]: all of the explanation, for one that can't be shown. */
@Composable
internal fun FeatureRow(feature: Feature, open: Boolean = false, onClick: () -> Unit) {
    val c = Oi.colors
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(shape).background(if (open) c.primarySoft else c.card).border(1.dp, if (open) c.primary else c.outline, shape)
            .clickable(onClick = onClick).padding(start = 14.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SymIcon(feature.topic.sym(), size = 20.dp, tint = if (open) c.onPrimarySoft else c.textMuted)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(feature.title, style = OiType.CardTitle, color = if (open) c.onPrimarySoft else c.text)
            Text(feature.how, style = OiType.Meta, color = if (open) c.onPrimarySoft else c.textMuted, maxLines = if (open) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis)
        }
        if (feature.place != null) SymIcon(Sym.ChevronRight, size = 20.dp, tint = c.textFaint)
    }
}

/** ⋯ → Find a feature: a side panel of the notebook, like Highlights & notes. */
@Composable
internal fun FeaturePanel(onShow: (Feature) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val c = Oi.colors
    var query by rememberSaveable { mutableStateOf("") }
    var opened by remember { mutableStateOf<String?>(null) }
    BackHandler(onBack = onClose)
    Column(
        modifier.width(400.dp).fillMaxHeight()
            .shadow(20.dp, RoundedCornerShape(26.dp)).blockTouches().clip(RoundedCornerShape(26.dp)).background(c.card)
            .border(1.dp, c.outline, RoundedCornerShape(26.dp)),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(c.primarySoft), contentAlignment = Alignment.Center) {
                SymIcon(Sym.TravelExplore, size = 22.dp, tint = c.onPrimarySoft)
            }
            Text("Find a feature", style = OiType.Section.copy(fontSize = OiType.Section.fontSize * 1.1f), color = c.text, maxLines = 1, modifier = Modifier.weight(1f))
            OiIconButton(Sym.Close, "Close", onClose, size = 40.dp)
        }
        FeatureFinder(query, { query = it; opened = null }, Modifier.weight(1f), opened) { f ->
            // The library is another screen: say where it is instead of leaving the notebook.
            if (f.place == null || f.place is Place.InLibrary) opened = f.id.takeIf { it != opened } else onShow(f)
        }
    }
}

/** The whole list over the library or Settings. */
@Composable
internal fun FeaturesDialog(startWith: String = "", onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf(startWith) }
    var shown by remember { mutableStateOf<Feature?>(null) }
    OiDialog(onDismiss = onDismiss, width = 600.dp, gap = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { DlgTitle("Find a feature", sym = Sym.TravelExplore) }
            OiIconButton(Sym.Close, "Close", onDismiss, size = 40.dp)
        }
        FeatureFinder(query, { query = it }, Modifier.weight(1f, fill = false).height(620.dp), side = 0.dp) { f -> if (!goStraight(f)) shown = f else onDismiss() }
    }
    shown?.let { f -> FeatureDialog(f, onDismiss = { shown = null }, onLeft = { shown = null; onDismiss() }) }
}

/** Settings and library pages open at once; true if [feature] was one. */
internal fun goStraight(feature: Feature): Boolean {
    val there = feature.place is Place.InSettings || feature.place is Place.InLibrary && feature.place.page != LibraryPage.HOME.name
    if (there) FeatureJump.show(feature, null)
    return there
}

/** How a feature works, with a button that shows it in the notebook used last. */
@Composable
internal fun FeatureDialog(feature: Feature, onDismiss: () -> Unit, onLeft: () -> Unit = onDismiss) {
    val app = LocalContext.current.applicationContext as OpeninkApp
    val library by app.library.state.collectAsState()
    val settings by app.settings.state.collectAsState()
    val inNotebook = feature.place is Place.InToolbar || feature.place is Place.InNotebook
    val last = if (!inNotebook) null else settings.recentNotebooks.firstNotNullOfOrNull { library.notebook(it) }
    OiDialog(onDismiss = onDismiss, gap = 14.dp) {
        DlgTitle(feature.title, sym = feature.topic.sym())
        DlgText(feature.how, size = 14.5f, color = Oi.colors.text)
        if (inNotebook && last == null) DlgText("Open a notebook to use it.")
        if (last != null) DlgHint("Opens “${last.title.ifBlank { "Untitled" }}”, the notebook you used last. Nothing in it changes.")
        DlgActions {
            DlgButton("Close", onDismiss, DlgKind.Quiet)
            if (last != null) DlgButton("Show me", { FeatureJump.show(feature, last.id); onLeft() }, DlgKind.Primary)
        }
    }
}

/** On the library's search page: up to three features that fit the words, above the notes. Nothing if none do. */
@Composable
internal fun FeatureStrip(query: String, onPick: (Feature) -> Unit, onAll: () -> Unit) {
    val c = Oi.colors
    val found = remember(query) { FeatureSearch.find(query, strict = true).found.take(3) }
    if (found.isEmpty()) return
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(c.card).border(1.dp, c.outline, shape).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SymIcon(Sym.TravelExplore, size = 20.dp, tint = c.textMuted)
        Text("Features", style = OiType.Count, color = c.textMuted)
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            found.forEach { f -> OiChip(f.title, selected = false, { onPick(f) }) }
        }
        OiButton("See all", onAll, kind = OiButtonKind.Text)
    }
}

/** "Report a bug" / "Suggest a feature": what is filled in, and the two ways to send it. */
@Composable
internal fun FeedbackDialog(kind: Feedback.Kind, words: String = "", onDismiss: () -> Unit) {
    val context = LocalContext.current
    val details = remember(words) { feedbackDetails(context, words) }
    fun open(address: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) }
            .onSuccess { onDismiss() }
            .onFailure { Toast.makeText(context, "No browser found", Toast.LENGTH_SHORT).show() }
    }
    OiDialog(onDismiss = onDismiss, gap = 14.dp) {
        DlgTitle(if (kind == Feedback.Kind.BUG) "Report a bug" else "Suggest a feature")
        DlgText("Both open in your browser. What you write is sent only when you submit it there.")
        SettingsGroup {
            SettingsValueChevronRow(title = "Quick form", hint = "No account needed. Only the developer reads it", onClick = { open(Feedback.form(kind, details)) })
            SettingsInsetRule()
            SettingsValueChevronRow(title = "GitHub", hint = "Needs a GitHub account. Everyone can read it and answer", onClick = { open(Feedback.gitHub(kind, details)) })
        }
        DlgHint("The link fills in: ${Feedback.filledIn(kind, details)}. You can change it there.")
        DlgActions { DlgButton("Cancel", onDismiss, DlgKind.Quiet) }
    }
}

private fun feedbackDetails(context: Context, words: String) = Feedback.Details(
    version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty(),
    tablet = "${Build.BRAND} ${Build.MODEL}", android = Build.VERSION.RELEASE.orEmpty(), words = words,
)
