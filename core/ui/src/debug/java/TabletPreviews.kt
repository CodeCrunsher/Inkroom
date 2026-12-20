package studio.paper.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private enum class View { Library, Editor, Markup, Signing, Split, Ask, Settings }

@Composable
private fun Sheet(modifier: Modifier, notes: Boolean) {
    Column(modifier.background(Paper.sheet).padding(40.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        Text(if (notes) "Field notes" else "Water cycles in the city", style = Paper.title)
        Text(if (notes) "What happens after heavy rain?" else "After a storm, water travels over roads and through soil.")
        Text(
            if (notes) "Roads drain fast. Earlier peak." else "Paved surfaces shorten the time between rain and peak runoff.",
            Modifier.background(Paper.ochre)
        )
        Canvas(Modifier.fillMaxWidth().height(210.dp)) {
            val w = size.width
            val h = size.height
            repeat(6) { drawLine(Color(0xFFDFE8E6), Offset(0f, it * h / 6), Offset(w, it * h / 6)) }
            val curve = Path().apply {
                moveTo(0f, h * .8f)
                cubicTo(.2f * w, .8f * h, .3f * w, .1f * h, .45f * w, .1f * h)
                cubicTo(.7f * w, .1f * h, .8f * w, .8f * h, w, .8f * h)
            }
            drawPath(curve, Paper.jade, style = Stroke(3.dp.toPx()))
        }
        Text(if (notes) "Compare the two sites next time." else "Fig. 3   Runoff above pavement")
    }
}

@Composable
private fun Mock(view: View) {
    PaperTheme(dark = false) {
        Surface(color = Paper.linen, modifier = Modifier.fillMaxSize()) {
            Column {
                Row(Modifier.fillMaxWidth().background(Paper.sheet).padding(18.dp), horizontalArrangement = Arrangement.spacedBy(Paper.gap)) {
                    Text(
                        when (view) {
                            View.Library -> "Library"
                            View.Settings -> "Settings"
                            View.Editor -> "Field notes"
                            View.Signing -> "Site visit.pdf"
                            View.Split -> "Water cycles.pdf   /   Field notes"
                            else -> "Water cycles.pdf"
                        },
                        Modifier.weight(1f),
                        style = Paper.title
                    )
                    if (view == View.Library) {
                        OutlinedButton({}) { Text("Import PDF") }
                        Button({}) { Text("New") }
                    } else if (view != View.Settings) {
                        TextButton({}) { Text("Split") }
                        TextButton({}) { Text("Ask") }
                        Button({}) { Text("Export copy") }
                    }
                }
                if (view in listOf(View.Split, View.Editor, View.Markup)) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.Center) {
                        val labels = if (view == View.Markup) listOf("Highlight", "Underline", "Strike") else listOf("Pen", "Erase", "Select", "Text")
                        labels.forEach { FilterChip(it == labels.first(), {}, { Text(it) }, Modifier.padding(horizontal = 6.dp)) }
                    }
                }
                Row(Modifier.fillMaxSize().padding(22.dp), horizontalArrangement = Arrangement.spacedBy(Paper.gap)) {
                    when (view) {
                        View.Library, View.Settings -> {
                            Column(Modifier.width(230.dp)) {
                                val labels = if (view == View.Library) listOf("Recent", "Favorites", "Trash", "Folders") else listOf("Writing", "Documents", "AI & privacy", "About device")
                                labels.forEach { SectionLabel(it) }
                            }
                            if (view == View.Library) {
                                listOf("Field notes", "Water cycles", "Site visit", "Reading log").forEachIndexed { i, label ->
                                    val shade = listOf(Paper.jade, Color(0xFF445D80), Color(0xFFAC553D), Color(0xFF715574))[i]
                                    Surface(shape = Paper.corner, color = shade, modifier = Modifier.weight(1f).height(254.dp)) {
                                        Text(label, Modifier.padding(20.dp), color = Color.White)
                                    }
                                }
                            } else {
                                Column {
                                    listOf("Stylus only", "Reject palm touches", "Show hover preview").forEachIndexed { i, label ->
                                        ListItem(headlineContent = { Text(label) }, trailingContent = { Switch(i != 2, {}) })
                                    }
                                }
                            }
                        }
                        View.Signing -> {
                            Column(Modifier.weight(1f).fillMaxHeight().background(Paper.sheet).padding(48.dp)) {
                                Text("Field visit confirmation", style = Paper.title)
                                Spacer(Modifier.height(130.dp))
                                SectionLabel("Visitor signature")
                                OutlinedButton({}) { Text("Place signature here") }
                            }
                            Column(Modifier.width(300.dp)) {
                                SectionLabel("Fill & sign")
                                Text("Visual signature only")
                                Button({}) { Text("New signature or initials") }
                                Text("Date     Text     ✓     ×")
                            }
                        }
                        else -> {
                            if (view == View.Markup) {
                                Column(Modifier.width(130.dp)) {
                                    (2..4).forEach {
                                        Box(Modifier.fillMaxWidth().padding(8.dp).height(132.dp).background(if (it == 3) Paper.mint else Paper.sheet)) {
                                            Text("Page $it", Modifier.padding(12.dp))
                                        }
                                    }
                                }
                            }
                            Sheet(Modifier.weight(1f).fillMaxHeight(), view == View.Editor)
                            if (view == View.Split) {
                                VerticalDivider(thickness = 6.dp)
                                Sheet(Modifier.weight(1f).fillMaxHeight(), true)
                            }
                            if (view == View.Ask) {
                                Column(Modifier.width(312.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                                    SectionLabel("Ask about this page")
                                    Text("Why does the peak come earlier?")
                                    Text("Your question and selected text will be sent to Google Gemini using your key.", Modifier.background(Paper.ochre).padding(14.dp))
                                    Button({}) { Text("Send to Gemini") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(widthDp = 1200, heightDp = 758, group = "Tablet review")
@Composable
private fun LibraryPreview() = Mock(View.Library)

@Preview(widthDp = 1200, heightDp = 758, group = "Tablet review")
@Composable
private fun EditorPreview() = Mock(View.Editor)

@Preview(widthDp = 1200, heightDp = 758, group = "Tablet review")
@Composable
private fun MarkupPreview() = Mock(View.Markup)

@Preview(widthDp = 1200, heightDp = 758, group = "Tablet review")
@Composable
private fun SigningPreview() = Mock(View.Signing)

@Preview(widthDp = 1200, heightDp = 758, group = "Tablet review")
@Composable
private fun SplitPreview() = Mock(View.Split)

@Preview(widthDp = 1200, heightDp = 758, group = "Tablet review")
@Composable
private fun AskPreview() = Mock(View.Ask)

@Preview(widthDp = 1200, heightDp = 758, group = "Tablet review")
@Composable
private fun SettingsPreview() = Mock(View.Settings)
