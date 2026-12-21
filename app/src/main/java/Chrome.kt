package studio.paper.app

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.graphics.PathParser
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.*

private val paths = mapOf(
    "list" to "M4 3.8H20Q22 3.8 22 6V18Q22 20 20 20H4Q2 20 2 18V6Q2 3.8 4 3.8ZM9 4V20M5 8H6M5 12H6M5 16H6",
    "folder" to "M2 7V5Q2 4 4 4H9L12 7H20Q22 7 22 9V18Q22 20 20 20H4Q2 20 2 18ZM2 10H22",
    "new" to "M14 4H5Q3 4 3 6V19Q3 21 5 21H18Q20 21 20 19V11M9 15L10 11L19 2L22 5L13 14ZM17 4L20 7",
    "more" to "M12 2.5a9.5 9.5 0 1 0 .01 0M7.4 12h.35M11.8 12h.35M16 12h.35",
    "search" to "M10 3a7 7 0 1 0 .01 0M15 15L21 21",
    "undo" to "M8 5L3 10L8 15M3 10H14C22 10 22 19 16 20",
    "redo" to "M16 5L21 10L16 15M21 10H10C2 10 2 19 8 20",
    "share" to "M7 9H4V21H20V9H17M12 15V2M7.5 6.5L12 2L16.5 6.5",
    "split" to "M4 4H20Q22 4 22 6V18Q22 20 20 20H4Q2 20 2 18V6Q2 4 4 4ZM12 4V20",
    "clip" to "M20 12L12 20C5 26 -2 17 4 11L12 3C17 -1 23 5 18 10L10 18C7 21 4 17 7 14L15 6",
    "pages" to "M7 3H20V17H7ZM4 7H3V21H16V20",
    "left" to "M15 5L8 12L15 19", "right" to "M9 5L16 12L9 19", "down" to "M5 9L12 16L19 9",
    "plus" to "M4 12H20M12 4V20",
    "pin" to "M13 2L22 11L19 12L15 16L15 20L4 9L8 9L12 5ZM9 15L3 21",
    "ai" to "M10 3Q9 11 2 12Q9 13 10 21Q11 13 18 12Q11 11 10 3ZM19 2V8M16 5H22",
    "mic" to "M9 5A3 3 0 0 1 15 5V12A3 3 0 0 1 9 12ZM5 10V12A7 7 0 0 0 19 12V10M12 19V22M8 22H16",
    "check" to "M9 6H21M9 17H21M2 6L4 8L7 3M4 15a2 2 0 1 0 .1 0",
    "lasso" to "M10 17C-2 16 0 4 12 4C24 4 26 17 12 17Q5 16 9 21Q12 23 13 20",
    "eraser" to "M3 13L13 3Q14 2 15 3L21 9L10 21H8L3 16ZM7 10L15 17M10 21H22",
    "expand" to "M3 10V3H10M3 3L10 10M14 14L21 21M14 21H21V14",
    "close" to "M5 5L19 19M5 19L19 5",
    "shapes" to "M4 4H15V15H4ZM16 10A6 6 0 1 1 10 16",
    "pan" to "M4 12V9Q6 7 8 12V5Q10 3 11 5V12V3Q13 1 14 3V12V5Q16 3 17 5V12V8Q20 6 20 9V15Q20 22 13 22Q8 22 4 12Z",
    "trash" to "M4 6H20M9 6V3H15V6M6 6L7 21H17L18 6M10 10V17M14 10V17",
    "scribble" to "M2 16Q9 -3 10 8T6 17Q4 13 12 9Q16 9 13 14T18 12Q17 17 22 12M12 20H22",
    "settings" to "M3 7H8M12 7H21M8 5H12V9H8ZM3 17H13M17 17H21M13 15H17V19H13Z",
    "import" to "M12 2V15M7 10L12 15L17 10M4 15V21H20V15",
    "bookmark" to "M6 3H18V21L12 16L6 21Z"
)
val inkColor @Composable get() = MaterialTheme.colorScheme.onSurface
val subtle @Composable get() = inkColor.copy(alpha = .60f)
val accent @Composable get() = MaterialTheme.colorScheme.primary
val base @Composable get() = MaterialTheme.colorScheme.surface
val rail @Composable get() = MaterialTheme.colorScheme.background
val rule @Composable get() = inkColor.copy(alpha = .11f)
val chosen @Composable get() = MaterialTheme.colorScheme.secondaryContainer

@Composable fun Glyph(key: String, color: Color = inkColor, size: Int = 22) {
    val path = remember(key) { PathParser.createPathFromPathData(paths[key] ?: paths.getValue("more")) }
    Canvas(Modifier.size(size.dp)) {
        val c = drawContext.canvas.nativeCanvas
        c.save()
        c.scale(this.size.width / 24, this.size.height / 24)
        c.drawPath(
            path,
            Paint(3).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.72f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                this.color = color.toArgb()
            }
        )
        c.restore()
    }
}

@Composable fun Btn(key: String, label: String, color: Color = inkColor, on: Boolean = false, size: Int = 22, click: () -> Unit) {
    IconButton(onClick = click, modifier = Modifier.size(46.dp).semantics { contentDescription = label }) {
        Box(Modifier.size(37.dp).background(if (on)chosen else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
            Glyph(key, if (on)accent else color, size)
        }
    }
}

@Composable fun Rule(vertical: Boolean = false) {
    if (vertical)VerticalDivider(Modifier.height(25.dp).padding(horizontal = 4.dp), color = rule)else HorizontalDivider(color = rule)
}

@Composable fun TinyInput(text: String, placeholder: String, modifier: Modifier = Modifier, changed: (String) -> Unit) {
    Row(modifier.clip(RoundedCornerShape(10.dp)).background(inkColor.copy(alpha = .058f)).padding(horizontal = 10.dp).height(39.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph("search", subtle, 17)
        Spacer(Modifier.width(7.dp))
        BasicTextField(
            text,
            changed,
            Modifier.weight(1f),
            textStyle = TextStyle(fontSize = 15.sp, color = inkColor),
            singleLine = true,
            cursorBrush = SolidColor(accent),
            decorationBox = { inner ->
                if (text.isEmpty())Text(placeholder, color = subtle, fontSize = 15.sp)
                inner()
            }
        )
        if (text.isNotEmpty())Btn("close", "Clear", subtle, size = 14) { changed("") }
    }
}

@Composable fun Thumb(w: Workspace, p: Page, mod: Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, p.revision) {
        withContext(Dispatchers.IO) { runCatching { snapshot(w.v, p, 160).asImageBitmap() } }.getOrNull()?.let { value = it }
    }
    Box(mod.clip(RoundedCornerShape(4.dp)).background(Color.White).border(.65.dp, rule, RoundedCornerShape(4.dp))) {
        bitmap?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop, alignment = Alignment.TopCenter) }
    }
}

@Composable fun Folders(w: Workspace) {
    Column(Modifier.width(194.dp).fillMaxHeight().background(rail).padding(horizontal = 13.dp).verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(19.dp))
        Text("Folders", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(7.dp))
        Spacer(Modifier.height(18.dp))
        val names = w.books.map { it.folder }.filter { it.isNotBlank() }.distinct().sorted()
        for (name in listOf("All notes", "Pinned") + names + "Trash") {
            val current = w.folder == name
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(if (current)inkColor.copy(alpha = .08f)else Color.Transparent).clickable {
                    w.folder = name
                    w.filter = ""
                    w.search("")
                }.padding(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Glyph(
                    when (name) {
                        "Pinned" -> "pin"
                        "Trash" -> "trash"
                        else -> "folder"
                    },
                    accent,
                    19
                )
                Text(name, Modifier.weight(1f).padding(start = 9.dp), fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Text("Tags", Modifier.padding(top = 26.dp, start = 8.dp, bottom = 8.dp), color = subtle, fontWeight = FontWeight.SemiBold)
        w.books.filterNot { it.trash }.flatMap { it.tags.split(",") }.map { it.trim() }.filter { it.isNotBlank() }.distinct().forEach { tag ->
            Text(
                "#$tag",
                Modifier.clickable {
                    w.folder = "All notes"
                    w.filter = if (w.filter == tag)"" else tag
                }.padding(9.dp),
                color = if (tag == w.filter)accent else inkColor
            )
        }
        TextButton({ w.mode = "New folder" }) { Text("New folder") }
    }
    VerticalDivider(color = rule)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Sidebar(w: Workspace, compact: Boolean) {
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 930
    val list = w.books.filter { b ->
        when (w.folder) {
            "Trash" -> b.trash
            "All notes" -> !b.trash
            "Pinned" -> b.pinned && !b.trash
            else -> b.folder == w.folder && !b.trash
        } &&
            (w.filter.isBlank() || w.filter in b.tags.split(",").map { it.trim() }) &&
            (w.query.isBlank() || b.id in w.matches || "${b.title} ${b.tags} ${b.folder}".contains(w.query, true) || b.pages.any { it.content.contains(w.query, true) })
    }
        .sortedWith(if (w.byName)compareBy { it.title.lowercase() } else compareByDescending { it.modified })
    Column(Modifier.then(if (compact)Modifier.fillMaxWidth()else Modifier.width(307.dp)).fillMaxHeight().background(rail)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Btn("folder", "Folders", accent, w.folders) { if (compact || narrow)w.mode = "Folders" else w.folders = !w.folders }
            Spacer(Modifier.weight(1f))
            Btn("import", "Import a PDF", accent) { w.mode = "Import" }
            Btn("settings", "Settings", accent) { w.mode = "Settings" }
            Btn("new", "New note", accent) {
                w.newNote()
                if (compact)w.sidebar = false
            }
        }
        Text(if (w.filter != "")"#" + w.filter else w.folder, Modifier.padding(start = 19.dp, top = 4.dp, bottom = 13.dp), fontWeight = FontWeight.Bold, fontSize = 31.sp, letterSpacing = (-.8).sp, maxLines = 1)
        TinyInput(w.query, "Search", Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { w.search(it) }
        androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            listOf(true, false).forEach { pin ->
                val group = list.filter { it.pinned == pin }
                if (group.isNotEmpty()) {
                    item {
                        Text(
                            if (pin) {
                                "Pinned"
                            } else if (w.byName) {
                                "By name"
                            } else {
                                "Notes"
                            },
                            Modifier.padding(start = 8.dp, top = 22.dp, bottom = 8.dp),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(group.size, key = { group[it].id }) { i ->
                        val b = group[i]
                        val p = b.pages.first()
                        val current = w.primary?.id == b.id
                        val shape = RoundedCornerShape(if (i == 0)12.dp else 0.dp, if (i == 0)12.dp else 0.dp, if (i == group.lastIndex)12.dp else 0.dp, if (i == group.lastIndex)12.dp else 0.dp)
                        val summary = when {
                            b.trash -> "Tap to restore"
                            p.pdf != "" -> "PDF · ${b.pages.size} pages"
                            p.marks.any { it.tool in drawing || it.tool == Tool.HandText } -> "Handwritten note"
                            else -> p.content.ifBlank { "No additional text" }
                        }
                        Column(
                            Modifier.clip(shape).background(if (current)chosen else base).combinedClickable(onLongClick = {
                                w.open(b)
                                w.mode = "Note"
                            }, onClick = {
                                if (b.trash) {
                                    w.replace(b.copy(trash = false))
                                } else {
                                    w.open(b, b.pages.indexOfFirst { it.id == w.matches[b.id] }.coerceAtLeast(0), w.query.isBlank())
                                    if (compact)w.sidebar = false
                                }
                            })
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(b.title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(b.modified)) + "   " + summary, color = subtle, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (b.folder != "") {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Glyph("folder", subtle, 14)
                                            Text(" " + b.folder, fontSize = 13.sp, color = subtle, maxLines = 1)
                                        }
                                    }
                                }
                                if (p.marks.isNotEmpty() || p.pdf != "" || p.image != "")Thumb(w, p, Modifier.padding(start = 7.dp).size(47.dp, 55.dp))
                            }
                            if (i != group.lastIndex)HorizontalDivider(Modifier.padding(start = 13.dp), color = rule)
                        }
                    }
                }
            }
            if (list.isEmpty())item { Text("No notes here", Modifier.padding(22.dp), color = subtle) }
        }
        Rule()
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ w.byName = !w.byName }) { Text(if (w.byName)"A–Z" else "Recent", fontSize = 13.sp) }
            Text("${list.size} " + if (list.size == 1)"note" else "notes", fontSize = 13.sp, color = subtle)
            Btn("new", "Create a blank note", accent) {
                w.newNote()
                if (compact)w.sidebar = false
            }
        }
    }
    VerticalDivider(color = rule)
}

@Composable fun Nib(tool: Tool, col: Color, active: Boolean, onTap: () -> Unit) {
    val rim = inkColor
    Box(
        Modifier.width(43.dp).height(59.dp).semantics {
            contentDescription = tool.label
            selected = active
        }.clickable { onTap() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(Modifier.size(36.dp, if (active)59.dp else 49.dp)) {
            val c = drawContext.canvas.nativeCanvas
            c.save()
            c.scale(size.width / 36, size.height / (if (active)59 else 49))
            val paint = Paint(3)
            fun path(data: String, tint: Color, outline: Boolean = false) {
                paint.color = tint.toArgb()
                paint.style = if (outline)Paint.Style.STROKE else Paint.Style.FILL
                paint.strokeWidth = .85f
                c.drawPath(PathParser.createPathFromPathData(data), paint)
            }
            val body = if (tool == Tool.Light)"M6 23L9 18H27L30 23V70H6Z" else "M9 70V25L15 10H21L27 25V70Z"
            path(body, Color(0xffe8e9ec))
            path(body, Color(0xffa4a6ad), true)
            paint.style = Paint.Style.FILL
            paint.shader = LinearGradient(9f, 0f, 27f, 0f, intArrayOf(0x14000000, 0xafffffff.toInt(), 0x00ffffff, 0x22000000), null, Shader.TileMode.CLAMP)
            c.drawRect(10f, 26f, 26f, 65f, paint)
            paint.shader = null
            when (tool) {
                Tool.Light -> {
                    path("M10 18V10L26 4V18Z", col)
                    path("M8 22H28V28H8Z", col)
                }
                Tool.Pencil -> {
                    path("M9 26L18 2L27 26L21 23L17 26L13 23Z", Color(0xffddb790))
                    path("M15 10L18 2L21 10Z", col)
                }
                Tool.Fountain -> {
                    path("M18 2L26 17L22 24H14L10 17Z", col)
                    path("M18 3V17", Color.White, true)
                    paint.style = Paint.Style.FILL
                    c.drawCircle(18f, 16f, 1.65f, paint)
                }
                Tool.Brush -> path("M14 17Q10 13 19 1Q18 7 22 12Q24 20 14 19Z", col)
                else -> {
                    path("M16 11V6L18 2L20 6V11Z", col)
                    path("M12 18L15 10H21L24 18Z", Color(0xffa5aaaf))
                }
            }
            path("M9 29H27V34H9Z", col)
            c.restore()
        }
    }
}
val palette = listOf(0xff222327, 0xff2462d3, 0xffdb3e47, 0xff19865e, 0xffffc619, 0xff8856bd, 0xffed782b, 0xfff483b1, 0xff8e96a1, 0xffffffff).map { it.toInt() }

@Composable fun Dock(w: Workspace) {
    val t = w.tools
    val main = w.favorites
    val group = if (t.kind in drawing && t.kind !in main && t.kind != Tool.Scribble)listOf(t.kind) + main.drop(1)else main
    fun use(tool: Tool) {
        if (t.kind == tool)w.mode = "Pens" else w.choose(tool)
    }
    Surface(shape = RoundedCornerShape(23.dp), color = base, shadowElevation = 7.dp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp).border(.6.dp, rule, RoundedCornerShape(23.dp))) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp).height(60.dp), verticalAlignment = Alignment.CenterVertically) {
            if (Extra.ENABLED) {
                val enabled = w.live.enabled(w.book?.id.orEmpty())
                val state = if (!enabled) {
                    "Off"
                } else if (w.ready) {
                    "On"
                } else {
                    "Setup"
                }
                Row(
                    Modifier.background(if (enabled)chosen else rail, CircleShape).clickable {
                        w.live.toggle()
                    }.semantics(mergeDescendants = true) { contentDescription = "Handwriting to text, $state" }.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Glyph("scribble", if (enabled)accent else inkColor, 21)
                    Text("  Text $state", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Rule(true)
            }
            group.forEach { kind ->
                Nib(
                    kind,
                    Color(
                        if (kind == t.kind) {
                            t.color
                        } else if (w.prefs.contains("color" + kind.name)) {
                            w.prefs.getInt("color" + kind.name, palette[0])
                        } else if (kind == Tool.Light) {
                            palette[4]
                        } else if (kind == Tool.Brush) {
                            palette[1]
                        } else {
                            palette[0]
                        }
                    ),
                    kind == t.kind
                ) { use(kind) }
            }
            Btn("eraser", "Erasers", on = t.kind in listOf(Tool.Erase, Tool.Rub)) { if (t.kind == Tool.Erase || t.kind == Tool.Rub)w.mode = "Pens" else w.choose(Tool.Erase) }
            Btn("lasso", "Lasso", on = t.kind == Tool.Lasso) { w.choose(Tool.Lasso) }
            Btn("shapes", "Shapes", on = t.kind in shapes) { w.mode = "Shapes" }
            Btn("pan", "Pan or follow links", on = t.kind == Tool.Hand) { w.choose(Tool.Hand) }
            Rule(true)
            palette.take(5).forEach { col ->
                Box(
                    Modifier.size(35.dp, 48.dp).clickable {
                        w.tools = t.copy(color = col)
                        if (w.selected.isNotEmpty())w.applyToSelection { it.copy(color = col, updated = now()) }
                    }.semantics { contentDescription = listOf("Black", "Blue", "Red", "Green", "Yellow")[palette.indexOf(col)] },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(27.dp).then(if (t.color == col)Modifier.border(2.dp, Color(col), CircleShape)else Modifier).padding(4.dp).background(Color(col), CircleShape))
                }
            }
            Btn("settings", "All pens, colors and sizes", size = 21) { w.mode = "Pens" }
        }
    }
}
