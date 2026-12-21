package studio.paper.app

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import android.util.Base64
import java.io.*
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.*
import kotlin.math.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject

fun uid() = UUID.randomUUID().toString()
fun now() = System.currentTimeMillis()
data class Dot(val x: Float, val y: Float, val t: Long = 0, val pressure: Float = .55f, val tilt: Float = 0f)
enum class Tool(val label: String, val size: Float) {
    Pen("Ballpoint", 3f),
    Fountain("Fountain", 5f),
    Pencil("Graphite", 3f),
    Brush("Brush", 11f),
    Fine("Fineliner", 1.6f),
    Chisel("Calligraphy", 8f),
    Marker("Marker", 12f),
    Light("Highlighter", 29f),
    Dash("Dashed", 3f),
    Scribble("Scribble", 3f),
    Erase("Stroke eraser", 28f),
    Rub("Partial eraser", 35f),
    Lasso("Lasso", 2f),
    Text("Type", 29f),
    Sticky("Sticky note", 26f),
    Line("Line", 3f),
    Rect("Rectangle", 3f),
    Oval("Ellipse", 3f),
    Arrow("Arrow", 3f),
    Image("Image", 1f),
    Hand("Pan", 1f),
    Link("Link", 26f),
    Check("Checklist", 25f),
    Heading("Heading", 42f),
    HandText("Handwriting", 40f),
    Mark("Underline", 2f),
    Table("Table", 24f)
}
val papers = listOf("Blank", "Ruled", "Wide", "Grid", "Dots", "Graph", "Cornell", "Music")

// Relative to the top left of a converted line. The unrotated baseline is y + height.
data class WordRun(val value: String, val x: Float, val y: Float, val width: Float, val height: Float) {
    val baseline get() = y + height
    fun scaled(by: Float) = copy(x = x * by, y = y * by, width = width * by, height = height * by)
    fun jsonData() = JSONArray(listOf(value, x, y, width, height))
}

private fun JSONObject.textRuns(): List<WordRun> {
    val list = optJSONArray("runs") ?: return emptyList()
    require(list.length() <= 10000)
    return List(list.length()) { i ->
        val entry = list.getJSONArray(i)
        fun n(index: Int) = entry.getDouble(index).toFloat().also { require(it.isFinite() && it in 0f..200000f) }
        WordRun(entry.getString(0), n(1), n(2), n(3), n(4)).also { require(it.width > 0f && it.height > 0f) }
    }
}

data class Mark(
    val tool: Tool,
    val dots: List<Dot>,
    val color: Int = 0xff232326.toInt(),
    val size: Float = tool.size,
    val text: String = "",
    val id: String = uid(),
    val time: Long = now(),
    val angle: Float = 0f,
    val asset: String = "",
    val updated: Long = time,
    val runs: List<WordRun> = emptyList()
) {
    val first get() = dots.first()
    val last get() = dots.last()
    val isText get() = tool in listOf(Tool.Text, Tool.Heading, Tool.Sticky, Tool.HandText, Tool.Link, Tool.Check, Tool.Table)
    val displayLines by lazy {
        val limit = ((975f - first.x) / (.55f * size)).toInt().coerceIn(5, 160)
        if (tool in listOf(Tool.HandText, Tool.Link, Tool.Table)) {
            text.lines()
        } else {
            text.lines().flatMap { line ->
                buildList {
                    var start = 0
                    while (line.length - start > limit) {
                        val space = line.lastIndexOf(' ', start + limit)
                        val end = if (space > start) space else start + limit
                        add(line.substring(start, end))
                        start = if (space > start) end + 1 else end
                    }
                    add(line.substring(start))
                }
            }
        }
    }
    val box by lazy {
        if (runs.isNotEmpty()) {
            val width = runs.maxOf { it.x + it.width }
            val height = runs.maxOf { it.baseline }
            if (angle == 0f)return@lazy Box(first.x, first.y, first.x + width, first.y + height)
            val r = angle * PI.toFloat() / 180
            val xs = listOf(0f, width * cos(r), -height * sin(r), width * cos(r) - height * sin(r))
            val ys = listOf(0f, width * sin(r), height * cos(r), width * sin(r) + height * cos(r))
            return@lazy Box(first.x + xs.min(), first.y + ys.min(), first.x + xs.max(), first.y + ys.max())
        }
        val width = if (isText)max(48f, displayLines.maxOf { it.length } * .54f * size) else 0f
        Box(dots.minOf { it.x }, dots.minOf { it.y }, dots.maxOf { it.x } + width, dots.maxOf { it.y } + if (isText)displayLines.size * size * 1.35f else 0f)
    }
    fun transform(cx: Float, cy: Float, dx: Float = 0f, dy: Float = 0f, scale: Float = 1f, degrees: Float = 0f): Mark {
        val r = degrees * PI.toFloat() / 180
        val p = dots.map {
            val x = (it.x - cx) * scale
            val y = (it.y - cy) * scale
            it.copy(x = cx + dx + x * cos(r) - y * sin(r), y = cy + dy + y * cos(r) + x * sin(r))
        }
        return copy(dots = p, runs = runs.map { it.scaled(scale) }, size = (size * scale).coerceIn(.3f, 240f), angle = angle + degrees, updated = now())
    }
}
data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val cx get() = (left + right) / 2
    val cy get() = (top + bottom) / 2
    fun contains(x: Float, y: Float, pad: Float = 0f) = x >= left - pad && y >= top - pad && x <= right + pad && y <= bottom + pad
}
data class Page(
    val id: String = uid(),
    val paper: String = "Blank",
    val pdf: String = "",
    val number: Int = 0,
    val image: String = "",
    val rotation: Int = 0,
    val marks: List<Mark> = emptyList(),
    val bookmark: Boolean = false,
    val indexed: String = "",
    val revision: String = uid(),
    val ratio: Float = 1.4142f,
    val script: String = ""
) {
    fun change(next: List<Mark>) = copy(marks = next, revision = uid(), script = "")
    val content get() = (marks.asSequence().map { it.text }.filter { it.isNotBlank() }.joinToString(" ") + " " + indexed + " " + script).trim()
}
data class Book(val title: String, val pages: List<Page> = listOf(Page()), val id: String = uid(), val folder: String = "", val tags: String = "", val pinned: Boolean = false, val trash: Boolean = false, val modified: Long = now(), val audio: Map<Long, String> = emptyMap()) {
    fun assets() = (pages.flatMap { p -> listOf(p.pdf, p.image) + p.marks.map { it.asset } } + audio.values).filter { it.isNotBlank() }.toSet()
    fun duplicate() = copy(id = uid(), title = "$title copy", pages = pages.map { it.copy(id = uid(), revision = uid()) }, modified = now(), pinned = false)
}
class History {
    private val back = ArrayDeque<Page>()
    private val forward = ArrayDeque<Page>()
    fun record(p: Page) {
        back.addLast(p)
        if (back.size > 160)back.removeFirst()
        forward.clear()
    }
    fun step(p: Page, redo: Boolean): Page? {
        val entry = (if (redo)forward else back).removeLastOrNull() ?: return null
        (if (redo)back else forward).addLast(p)
        return entry.copy(revision = uid())
    }
}
private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
private fun json(vararg pairs: Pair<String, Any>) = JSONObject(mapOf(*pairs))
private fun JSONObject.num(k: String) = getDouble(k).toFloat().also { require(it.isFinite() && abs(it) < 1000000) }
fun Mark.meta() = json("tool" to tool.name, "id" to id, "time" to time, "color" to color, "size" to size, "text" to text, "angle" to angle, "asset" to asset, "updated" to updated).also { if (runs.isNotEmpty())it.put("runs", JSONArray(runs.map { word -> word.jsonData() })) }
fun encodeMarks(marks: List<Mark>): ByteArray {
    val bytes = ByteArrayOutputStream()
    DataOutputStream(GZIPOutputStream(bytes)).use { out ->
        out.writeInt(1)
        out.writeInt(marks.size)
        for (m in marks) {
            out.writeInt(m.dots.size)
            for (p in m.dots) {
                out.writeFloat(p.x)
                out.writeFloat(p.y)
                out.writeLong(p.t)
                out.writeShort((p.pressure * 10000).roundToInt())
                out.writeShort((p.tilt * 10000).roundToInt())
            }
        }
    }
    return bytes.toByteArray()
}
private fun safe(s: String) = s.also { require(it.matches(Regex("[a-zA-Z0-9_-]{1,90}"))) }
fun decodeMarks(array: JSONArray, bytes: ByteArray): List<Mark> = DataInputStream(GZIPInputStream(bytes.inputStream())).use { input ->
    require(input.readInt() == 1 && input.readInt() == array.length() && array.length() <= 100000)
    var left = 2000000
    array.objects().map { o ->
        val n = input.readInt()
        require(n in 1..left)
        left -= n
        val points = List(n) { Dot(input.readFloat(), input.readFloat(), input.readLong(), input.readShort() / 10000f, input.readShort() / 10000f).also { require(abs(it.x) < 100000 && abs(it.y) < 100000) } }
        Mark(Tool.valueOf(o.getString("tool")), points, o.getInt("color"), o.num("size").coerceIn(.3f, 240f), o.getString("text").take(100000), safe(o.getString("id")), o.getLong("time"), o.num("angle"), o.optString("asset"), o.optLong("updated", o.getLong("time")), o.textRuns())
    }
}
private fun Book.manifest() = json(
    "schema" to 1, "id" to id, "title" to title, "folder" to folder, "tags" to tags, "pinned" to pinned, "trash" to trash, "modified" to modified,
    "audio" to JSONObject(audio.mapKeys { it.key.toString() }), "pages" to JSONArray(pages.map { p -> json("id" to p.id, "paper" to p.paper, "pdf" to p.pdf, "number" to p.number, "image" to p.image, "rotation" to p.rotation, "bookmark" to p.bookmark, "revision" to p.revision, "ratio" to p.ratio) })
)
private fun atomic(file: File, data: ByteArray) {
    file.parentFile?.mkdirs()
    val target = AtomicFile(file)
    val out = target.startWrite()
    try {
        out.write(data)
        target.finishWrite(out)
    } catch (e: Throwable) {
        target.failWrite(out)
        throw e
    }
}
private fun readBook(dir: File): Book {
    val root = JSONObject(AtomicFile(File(dir, "manifest.json")).readFully().decodeToString())
    require(root.getInt("schema") == 1)
    val sounds = root.optJSONObject("audio") ?: JSONObject()
    val pages = root.getJSONArray("pages").objects().map { o ->
        val rev = safe(o.getString("revision"))
        val obj = JSONObject(File(dir, "pages/$rev.json").readText())
        val marks = decodeMarks(obj.getJSONArray("marks"), File(dir, "pages/$rev.ink").readBytes())
        Page(safe(o.getString("id")), o.getString("paper"), o.optString("pdf"), o.optInt("number"), o.optString("image"), o.optInt("rotation"), marks, o.optBoolean("bookmark"), obj.optString("indexed"), rev, o.optDouble("ratio", 1.4142).toFloat().coerceIn(.15f, 8f), obj.optString("script"))
    }
    require(pages.isNotEmpty() && pages.size <= 5000 && pages.map { it.id }.distinct().size == pages.size)
    return Book(root.getString("title"), pages, safe(root.getString("id")), root.optString("folder"), root.optString("tags"), root.optBoolean("pinned"), root.optBoolean("trash"), root.getLong("modified"), sounds.keys().asSequence().associate { it.toLong() to sounds.getString(it) })
}
private fun copyLimited(input: InputStream, out: OutputStream, limit: Long): Long {
    val buffer = ByteArray(65536)
    var n = 0L
    while (true) {
        val len = input.read(buffer)
        if (len < 0)break
        n += len
        require(n <= limit) { "File exceeds import limit" }
        out.write(buffer, 0, len)
    }
    return n
}
fun hashFile(file: File): String {
    val hash = MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered().use { input ->
        val b = ByteArray(65536)
        while (true) {
            val n = input.read(b)
            if (n < 0)break
            hash.update(b, 0, n)
        }
    }
    return hash.digest().joinToString("") { "%02x".format(it) }
}
class Vault(val context: Context) {
    val root = File(context.filesDir, "books").apply { mkdirs() }
    val assets = File(context.filesDir, "assets").apply { mkdirs() }
    fun asset(hash: String) = File(assets, hash.also { require(it.matches(Regex("[0-9a-f]{64}"))) })
    fun ingest(input: InputStream, limit: Long = 256L * 1024 * 1024): String {
        val temp = File.createTempFile("incoming", ".part", assets)
        try {
            temp.outputStream().use { copyLimited(input, it, limit) }
            val hash = hashFile(temp)
            require(asset(hash).exists() || temp.renameTo(asset(hash)))
            return hash
        } finally {
            temp.delete()
        }
    }
    fun ingest(uri: Uri) = context.contentResolver.openInputStream(uri)!!.use { ingest(it) }
    fun load(): List<Book> = root.listFiles().orEmpty().filter { it.isDirectory && File(it, "manifest.json").exists() }.map { readBook(it) }

    @Synchronized fun save(book: Book) {
        val dir = File(root, safe(book.id))
        val folder = File(dir, "pages").apply { mkdirs() }
        val live = HashSet<String>()
        for (p in book.pages) {
            live.add(p.revision)
            val data = File(folder, "${p.revision}.json")
            if (!data.exists()) {
                atomic(File(folder, "${p.revision}.ink"), encodeMarks(p.marks))
                atomic(data, json("marks" to JSONArray(p.marks.map { it.meta() }), "indexed" to p.indexed, "script" to p.script).toString().toByteArray())
            }
        }
        atomic(File(dir, "manifest.json"), book.manifest().toString().toByteArray())
        folder.listFiles()?.filter { it.nameWithoutExtension !in live }?.forEach { it.delete() }
    }

    @Synchronized fun backup(books: List<Book>, out: OutputStream) {
        ZipOutputStream(out.buffered()).use { z ->
            val hashes = mutableSetOf<String>()
            for (book in books) {
                val base = "books/${book.id}/"
                fun entry(key: String, bytes: ByteArray) {
                    z.putNextEntry(ZipEntry(base + key))
                    z.write(bytes)
                    z.closeEntry()
                }
                entry("manifest.json", book.manifest().toString().toByteArray())
                for (p in book.pages.distinctBy { it.revision }) {
                    entry("pages/${p.revision}.ink", encodeMarks(p.marks))
                    entry("pages/${p.revision}.json", json("marks" to JSONArray(p.marks.map { it.meta() }), "indexed" to p.indexed, "script" to p.script).toString().toByteArray())
                }
                hashes.addAll(book.assets())
            }
            for (hash in hashes) {
                z.putNextEntry(ZipEntry("assets/$hash"))
                asset(hash).inputStream().use { it.copyTo(z) }
                z.closeEntry()
            }
        }
    }
    fun restore(input: InputStream, sync: Boolean = false): List<Book> {
        val temp = File(context.cacheDir, uid()).apply { mkdirs() }
        try {
            var remaining = 1024L * 1024 * 1024
            ZipInputStream(input.buffered()).use { z ->
                var entries = 0
                while (true) {
                    val e = z.nextEntry ?: break
                    require(++entries <= 20000 && e.name.matches(Regex("assets/[0-9a-f]{64}|books/[a-zA-Z0-9_-]+/(manifest[.]json|pages/[a-zA-Z0-9_-]+[.](json|ink))")))
                    val f = File(temp, e.name)
                    require(!f.exists())
                    f.parentFile!!.mkdirs()
                    remaining -= f.outputStream().use { copyLimited(z, it, min(remaining, if (e.name.startsWith("assets/"))268435456L else 16777216L)) }
                }
            }
            val books = File(temp, "books").listFiles().orEmpty().map { readBook(it).let { old -> old.copy(id = if (sync)old.id else uid(), modified = if (sync)old.modified else now(), pages = old.pages.map { p -> p.copy(id = uid(), revision = uid()) }) } }
            require(books.isNotEmpty())
            for (hash in books.flatMap { it.assets() }.distinct()) {
                val target = asset(hash)
                val file = File(temp, "assets/$hash")
                require(hashFile(file) == hash)
                if (!target.exists())require(file.renameTo(target))
            }
            return books
        } finally {
            temp.deleteRecursively()
        }
    }
}
