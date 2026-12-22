package studio.paper.app

import android.app.Application
import android.content.Context
import android.graphics.*
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.io.*
import java.lang.ref.WeakReference
import kotlin.math.*
import kotlinx.coroutines.*
import studio.paper.core.recognition.Point

private object Disk {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    val books = mutableStateListOf<Book>()
    var loaded by mutableStateOf(false)
    var loading = false
    var error by mutableStateOf("")
    val history = object : LinkedHashMap<String, History>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, History>?) = size > 24
    }
    var index: NoteIndex? = null
    fun start(v: Vault) {
        if (loading)return
        loading = true
        scope.launch {
            try {
                PDFBoxResourceLoader.init(v.context)
                val all = v.load().ifEmpty { starterPages().onEach { v.save(it) } }
                withContext(Dispatchers.Main) {
                    books.addAll(all.sortedByDescending { it.modified })
                    loaded = true
                }
                index = NoteIndex(v.context).also { i -> all.forEach { i.put(it) } }
            } catch (e: LinkageError) {
                withContext(Dispatchers.Main) { error = "Search extension unavailable. Using plain search." }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { error = if (loaded)"Index unavailable. Using plain search." else "Unable to read notes. Local files kept intact." }
            }
        }
    }

    // Keep at most one waiting snapshot per book behind the current atomic write.
    private val queued = mutableMapOf<String, Book>()
    fun write(v: Vault, b: Book) {
        val id = b.id
        if (synchronized(queued) { queued.put(id, b) } != null)return
        scope.launch {
            val latest = synchronized(queued) { queued.remove(id) } ?: return@launch
            try {
                v.save(latest)
                index?.put(latest)
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { error = "Save or indexing failed. Export a backup before closing." }
            }
        }
    }
}
class Workspace(app: Application) : AndroidViewModel(app) {
    val v = Vault(app)
    val prefs = app.getSharedPreferences("workspace", Context.MODE_PRIVATE)
    val safe = SafeStore(app)
    val books get() = Disk.books
    val loaded get() = Disk.loaded
    val warning get() = Disk.error
    var bookId by mutableStateOf(prefs.getString("current", "").orEmpty())
    var pageNo by mutableIntStateOf(0)
    var second by mutableStateOf("")
    var otherNo by mutableIntStateOf(0)
    var right by mutableStateOf(false)
    var fraction by mutableFloatStateOf(.5f)
    var dynamic by mutableStateOf(prefs.getBoolean("dynamic", false))
    var favorites by mutableStateOf(prefs.getString("favorites", "Pen,Fountain,Pencil,Brush,Light").orEmpty().split(",").map { Tool.valueOf(it) })
    var sidebar by mutableStateOf(true)
    var folders by mutableStateOf(false)
    var folder by mutableStateOf("All notes")
    var filter by mutableStateOf("")
    var byName by mutableStateOf(false)
    var selected by mutableStateOf(emptySet<String>())
    var copied by mutableStateOf(emptyList<Mark>())
    private var sheetRef = WeakReference<Sheet>(null)
    var sheet: Sheet?
        get() = sheetRef.get()
        set(value) {
            sheetRef = WeakReference(value)
        }
    val palm = PenPresence()
    var tools by mutableStateOf(ToolState(stylus = !prefs.getBoolean("fingerDrawing", false)))
    var dockTop by mutableStateOf(prefs.getBoolean("top", false))
    var fullscreen by mutableStateOf(false)
    var mode by mutableStateOf("")
    var query by mutableStateOf("")
    var matches by mutableStateOf(emptyMap<String, String>())
    var engine: studio.paper.core.recognition.HandwritingRecognizer? = Services.handwriting
    var gestures by mutableStateOf(prefs.getBoolean("gestures", false))
    var linear by mutableStateOf(prefs.getBoolean("linear", false))
    var ready by mutableStateOf(false)
    var message by mutableStateOf("")
    private val classifiers = mutableMapOf<String, Job>()
    fun cancelClassifier(pid: String) {
        classifiers.remove(pid)?.cancel()
    }
    val live = LiveInk(this)
    var editText by mutableStateOf("")
    var anchor by mutableStateOf(Dot(80f, 150f))
    var editing by mutableStateOf<Mark?>(null)
    var src by mutableStateOf<SourceInfo?>(null)
    var selectedWords by mutableStateOf(emptySet<Int>())
    var pdfSearch by mutableStateOf("")
    var prompt by mutableStateOf("")
    var answer by mutableStateOf("")
    var aiAction by mutableStateOf("")
    var aiPic by mutableStateOf(false)
    var aiJob: Job? = null
    var cloud: Cloud? = null
    var busy by mutableStateOf("")
    var status by mutableStateOf("")
    var provider by mutableStateOf(prefs.getString("provider", "Off") ?: "Off")
    var model by mutableStateOf(prefs.getString("model", "").orEmpty())
    var endpoint by mutableStateOf(prefs.getString("endpoint", "https://api.openai.com/v1").orEmpty())
    val primary get() = books.find { it.id == bookId && !it.trash } ?: books.firstOrNull { !it.trash }
    val secondary get() = books.find { it.id == second && !it.trash }
    val book get() = if (right)secondary ?: primary else primary
    val page get() = book?.pages?.let { it[(if (right)otherNo else pageNo).coerceIn(it.indices)] }
    val selectedMarks get() = page?.marks.orEmpty().filter { it.id in selected }
    override fun onCleared() {
        live.close()
        super.onCleared()
    }

    private var lookup: Job? = null
    init {
        Disk.start(v)
        viewModelScope.launch {
            runCatching { ready = Services.handwriting?.ready() == true }
        }
        viewModelScope.launch {
            snapshotFlow { loaded }.collect { if (it && primary != null)open(primary!!, remember = true) }
        }
    }
    fun notify(text: String) {
        Toast.makeText(v.context, text, Toast.LENGTH_SHORT).show()
    }
    fun job(label: String, act: suspend () -> Unit) {
        if (busy != "")return
        busy = label
        viewModelScope.launch {
            try {
                act()
            } catch (e: Exception) {
                notify(e.message?.take(110) ?: "Unable to finish. Please retry.")
            } finally {
                busy = ""
            }
        }
    }
    fun replace(b: Book, stamp: Boolean = true) {
        val next = if (stamp)b.copy(modified = now())else b
        val i = books.indexOfFirst { it.id == b.id }
        if (i < 0) {
            books.add(next)
        } else {
            val old = books[i]
            if (b.trash || old.pages.size != b.pages.size || old.pages.indices.any { old.pages[it].id != b.pages[it].id }) {
                val visible = listOfNotNull(pageNo.takeIf { bookId == b.id }, otherNo.takeIf { second == b.id })
                val retained = if (b.trash)emptySet()else visible.mapNotNull { b.pages.getOrNull(it)?.id }.toSet()
                visible.mapNotNull { old.pages.getOrNull(it)?.id }.filterNot { it in retained }.forEach { live.cancel(it) }
            }
            books[i] = next
        }
        Disk.write(v, next)
    }
    fun open(b: Book, index: Int = 0, remember: Boolean = false) {
        live.clear()
        right = false
        bookId = b.id
        mode = ""
        selected = emptySet()
        selectedWords = emptySet()
        src = null
        pdfSearch = ""
        pageNo = (if (remember)prefs.getInt("at" + b.id, index)else index).coerceIn(b.pages.indices)
        second = prefs.getString("pair" + b.id, "").orEmpty()
        otherNo = prefs.getInt("other" + b.id, 0).coerceIn(0, secondary?.pages?.lastIndex ?: 0)
        fraction = prefs.getFloat("fraction" + b.id, .5f)
        prefs.edit().putString("current", b.id).putInt("at" + b.id, pageNo).apply()
    }
    fun split(b: Book?) {
        val previous = secondary?.pages?.getOrNull(otherNo)?.id
        second = b?.id.orEmpty()
        right = false
        otherNo = if (second == bookId)(pageNo + 1).coerceAtMost(b?.pages?.lastIndex ?: 0)else 0
        if (previous != null && previous != primary?.pages?.getOrNull(pageNo)?.id && previous != secondary?.pages?.getOrNull(otherNo)?.id)live.cancel(previous)
        prefs.edit().putString("pair" + bookId, second).putInt("other" + bookId, otherNo).apply()
        mode = ""
        selected = emptySet()
    }
    fun go(index: Int) {
        val i = index.coerceIn(book!!.pages.indices)
        page?.id?.let { if (it != book!!.pages[i].id)live.cancel(it) }
        if (right)otherNo = i else pageNo = i
        prefs.edit().putInt((if (right)"other" else "at") + bookId, i).apply()
        selected = emptySet()
        selectedWords = emptySet()
        src = null
        pdfSearch = ""
    }
    fun newNote(name: String = "Untitled", pages: List<Page> = listOf(Page()), dest: String = if (folder in listOf("All notes", "Pinned", "Trash"))"" else folder) {
        val b = Book(name, pages, folder = dest)
        replace(b)
        open(b)
        filter = ""
        folder = "All notes"
        query = ""
    }
    fun modify(bid: String, pid: String, historyEntry: Boolean = true, stamp: Boolean = historyEntry, change: (Page) -> Page) {
        val b = books.firstOrNull { it.id == bid } ?: return
        val old = b.pages.find { it.id == pid } ?: return
        val next = change(old)
        if (next == old)return
        if (historyEntry)Disk.history.getOrPut(pid) { History() }.record(old)
        replace(b.copy(pages = b.pages.map { if (it.id == pid)next.copy(revision = uid()) else it }), stamp)
    }
    fun update(f: (Page) -> Page) {
        val b = book ?: return
        val p = page ?: return
        modify(b.id, p.id, change = f)
    }
    fun undo(redo: Boolean = false) {
        val p = page ?: return
        live.cancel(p.id)
        val q = Disk.history[p.id]?.step(p, redo) ?: return
        modify(book!!.id, p.id, false, stamp = true) { q }
        selected = emptySet()
    }
    fun add(m: Mark) {
        update { it.change(it.marks + m) }
    }
    fun choose(t: Tool) {
        if (t == Tool.Scribble && !ready) {
            mode = "Handwriting"
            return
        }
        val color = if (t == Tool.Light) {
            0xffffcc29.toInt()
        } else if (tools.kind == Tool.Light) {
            0xff232429.toInt()
        } else {
            tools.color
        }
        tools = tools.copy(kind = t, width = prefs.getFloat("width" + t.name, t.size), color = prefs.getInt("color" + t.name, color))
        if (t != Tool.Lasso)selected = emptySet()
        mode = ""
    }
    fun editAt(pt: Dot, entry: Mark? = null) {
        anchor = pt
        editing = entry
        editText = entry?.text ?: when (tools.kind) {
            Tool.Check -> "☐ "
            Tool.Table -> "Task       | Owner     | Due\n-----------|-----------|-----\n"
            Tool.Link -> "https://"
            else -> ""
        }
        mode = "Text"
    }
    fun submitText() {
        if (editText.isNotBlank()) {
            val m = editing
            if (m == null) {
                val t = tools.kind.takeIf { it in setOf(Tool.Check, Tool.Table, Tool.Heading, Tool.HandText, Tool.Link, Tool.Sticky, Tool.Text) } ?: Tool.Text
                add(Mark(t, listOf(anchor), if (t == Tool.Link)0xff195db0.toInt() else tools.color, t.size, editText))
            } else {
                update { p -> p.change(p.marks.map { if (it.id == m.id)m.copy(text = editText, updated = now(), runs = if (editText == m.text)m.runs else emptyList())else it }) }
            }
        }
        selected = emptySet()
        mode = ""
    }
    fun applyToSelection(f: (Mark) -> Mark?) {
        update { p -> p.change(p.marks.mapNotNull { if (it.id in selected)f(it)else it }) }
    }
    fun transform(scale: Float = 1f, degrees: Float = 0f) {
        val list = selectedMarks
        if (list.isEmpty())return
        val x = (list.minOf { it.box.left } + list.maxOf { it.box.right }) / 2
        val y = (list.minOf { it.box.top } + list.maxOf { it.box.bottom }) / 2
        applyToSelection { it.transform(x, y, scale = scale, degrees = degrees) }
    }
    fun paste(list: List<Mark> = copied) {
        val new = list.map { it.transform(0f, 0f, 32f, 32f).copy(id = uid(), time = now()) }
        update { it.change(it.marks + new) }
        choose(Tool.Lasso)
        selected = new.map { it.id }.toSet()
    }
    fun modelDownload() {
        val engine = this.engine ?: return
        job("Downloading English over Wi-Fi") {
            withTimeout(150000) {
                engine.download()
                ready = engine.ready()
            }
            if (ready) {
                mode = ""
                if (!tools.kind.isWriting())choose(Tool.Pen)
                notify("English is ready offline")
            }
        }
    }
    private fun classifyStroke(bid: String, pid: String, raw: Mark) {
        val bounds = raw.box
        val width = bounds.right - bounds.left
        val height = bounds.bottom - bounds.top
        if (raw.dots.size < 10 || width < 38f || height < 14f)return
        val closed = distance(raw.first, raw.last) < max(width, height) * .28f
        val changes = raw.dots.zipWithNext().map { it.second.x - it.first.x }.filter { abs(it) > 2 }.map { it.sign }.zipWithNext().count { it.first != it.second }
        if (!closed && changes < 3)return
        cancelClassifier(pid)
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val line = listOf(raw.dots.map { Point(it.x, it.y, it.t) })
            val result = runCatching { withTimeout(2500) { Services.classify(line, closed) } }.getOrNull()?.lowercase() ?: return@launch
            val current = books.find { it.id == bid }?.pages?.find { it.id == pid } ?: return@launch
            if (!live.enabled(bid) || page?.id != pid || current.marks.lastOrNull() != raw)return@launch
            val others = current.marks.dropLast(1)
            val enclosed = others.filter { inPolygon(Dot(it.box.cx, it.box.cy), raw.dots) }
            val marks = when {
                closed && result == "ellipse" && enclosed.isNotEmpty() && page?.id == pid -> {
                    choose(Tool.Lasso)
                    selected = enclosed.map { it.id }.toSet()
                    others
                }
                closed && result in setOf("rectangle", "ellipse") -> {
                    val kind = if (result == "rectangle")Tool.Rect else Tool.Oval
                    others + raw.copy(tool = kind, dots = shapeDots(kind, Dot(bounds.left, bounds.top), Dot(bounds.right, bounds.bottom)), updated = now())
                }
                !closed && result == "scribble" -> erase(others, raw.dots, 10f, false).takeIf { it.size < others.size } ?: return@launch
                else -> return@launch
            }
            modify(bid, pid) { it.change(marks) }
            live.cancel(pid)
        }
        classifiers[pid] = job
        job.invokeOnCompletion { if (classifiers[pid] === job)classifiers.remove(pid) }
        job.start()
    }
    fun stroke(bid: String, pid: String, marks: List<Mark>, m: Mark?) {
        modify(bid, pid) { if (m != null)it.change(it.marks + m)else it.change(marks) }
        if (m == null) {
            live.cancel(pid)
            return
        }
        if (!live.enabled(bid))return
        if (gestures && m.tool.isWriting())classifyStroke(bid, pid, m)
        live.append(bid, pid, m)
    }
    fun search(s: String) {
        query = s
        lookup?.cancel()
        lookup = viewModelScope.launch {
            delay(130)
            matches = withContext(Dispatchers.IO) { runCatching { Disk.index?.find(s) }.getOrNull().orEmpty() }
        }
    }
    fun inspectPage() {
        val p = page ?: return
        val b = book ?: return
        job("Reading PDF") {
            val details = withContext(Dispatchers.IO) { inspect(v, p) }
            if (details.body.isNotBlank())modify(b.id, p.id, false) { it.copy(indexed = details.body) }
            if (page?.id == p.id) {
                src = details
                selectedWords = emptySet()
                mode = "PDF text"
            }
        }
    }
    fun form(key: String, value: String) {
        val b = book ?: return
        val p = page ?: return
        job("Updating a private copy") {
            val hash = withContext(Dispatchers.IO) { fill(v, p.pdf, key, value) }
            val current = books.find { it.id == b.id } ?: return@job
            replace(current.copy(pages = current.pages.map { if (it.pdf == p.pdf)it.copy(pdf = hash, revision = uid())else it }))
            src = null
            mode = ""
        }
    }
    fun indexPdf(bid: String, hash: String) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) { pdfSearchPages(v, hash) }
                val b = books.find { it.id == bid } ?: return@launch
                if (text.isNotEmpty()) {
                    replace(
                        b.copy(
                            pages = b.pages.map { p ->
                                if (p.pdf == hash && p.indexed.isBlank() && p.number in text)p.copy(indexed = text.getValue(p.number), revision = uid())else p
                            }
                        ),
                        false
                    )
                }
            } catch (e: Exception) {
                notify("PDF text indexing unavailable. Try OCR on individual pages.")
            }
        }
    }
    fun importFile(uri: Uri, kind: String, title: String) {
        val b = book
        val p = page
        job("Importing") {
            withTimeout(90000) {
                when (kind) {
                    "Restore" -> {
                        val list = withContext(Dispatchers.IO) { v.context.contentResolver.openInputStream(uri)!!.use { v.restore(it) } }
                        list.forEach { replace(it) }
                        open(list.first())
                    }
                    "Image", "Background", "Photo signature" -> {
                        val (hash, ratio) = withContext(Dispatchers.IO) {
                            val h = v.ingest(uri)
                            val bmp = sampleImage(v.asset(h))
                            h to (bmp.height.toFloat() / bmp.width)
                        }
                        if (b != null && p != null) {
                            val width = minOf(430f, p.ratio * 680f / ratio)
                            val image = Mark(Tool.Image, listOf(Dot(90f, 155f), Dot(90f + width, 155f + width * ratio)), asset = hash)
                            modify(b.id, p.id) {
                                if (kind == "Background") it.copy(image = hash, paper = "Blank", pdf = "", ratio = ratio.coerceIn(.15f, 8f)) else it.change(it.marks + image)
                            }
                            if (kind != "Background" && page?.id == p.id) {
                                choose(Tool.Lasso)
                                selected = setOf(image.id)
                            }
                        }
                    }
                    else -> {
                        val pages = withContext(Dispatchers.IO) { pdfPages(v, v.ingest(uri)) }
                        if (kind == "Merge" && b != null) {
                            val current = books.first { it.id == b.id }
                            replace(current.copy(pages = current.pages + pages))
                            go(current.pages.size)
                        } else {
                            newNote(title.removeSuffix(".pdf"), pages)
                        }
                        indexPdf(if (kind == "Merge" && b != null)b.id else book!!.id, pages.first().pdf)
                    }
                }
                mode = ""
            }
        }
    }
    fun export(uri: Uri, kind: String) {
        val b = book ?: return
        val p = page ?: return
        val all = books.toList()
        job("Exporting a copy") {
            withContext(Dispatchers.IO) {
                v.context.contentResolver.openOutputStream(uri, "w")!!.use { out ->
                    when (kind) {
                        "Backup" -> v.backup(all, out)
                        "Bundle" -> v.backup(listOf(b), out)
                        "PNG" -> require(snapshot(v, p).compress(Bitmap.CompressFormat.PNG, 100, out))
                        else -> exportPdf(v, if (kind == "Extract")listOf(p)else b.pages, out)
                    }
                }
            }
            notify("Copy saved")
        }
    }
}
