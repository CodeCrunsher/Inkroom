package studio.paper.app

import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import studio.paper.core.recognition.HandwritingRecognizer
import studio.paper.core.recognition.Point
import studio.paper.core.recognition.normalize

// Session state belongs to a window. Settings follow the application and the note.
class LiveInk(private val w: Workspace) {
    private val prefs get() = w.prefs
    private var generation by mutableIntStateOf(0)
    private val tasks = mutableMapOf<String, Job>()
    private val pending = mutableMapOf<String, MutableSet<String>>()
    private val failed = mutableStateMapOf<String, Set<String>>()
    private val reading = mutableStateMapOf<String, Boolean>()
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when {
            key == "fingerDrawing" -> w.tools = w.tools.copy(stylus = !prefs.getBoolean("fingerDrawing", false))
            key?.startsWith("live.") == true -> {
                generation++
                val note = key.removePrefix("live.")
                for (book in w.books) {
                    if ((note == "default" || note == book.id) && !enabled(book.id)) {
                        book.pages.forEach { cancel(it.id) }
                    }
                }
            }
        }
    }
    init {
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
    }
    fun close() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        clear()
    }
    val defaultOn get() = generation.let { prefs.getBoolean("live.default", false) }
    val delayMs get() = generation.let { prefs.getInt("live.pause", 650).coerceIn(300, 2000) }
    fun setPause(ms: Int) {
        prefs.edit().putInt("live.pause", ms.coerceIn(300, 2000)).apply()
    }
    fun overrideFor(id: String): Boolean? = generation.let { if (prefs.contains("live.$id"))prefs.getBoolean("live.$id", false)else null }
    fun enabled(id: String) = w.engine != null && (overrideFor(id) ?: defaultOn)
    fun configure(on: Boolean?, note: String? = null) {
        if (w.engine == null)return
        val key = "live." + (note ?: "default")
        if (on == null)prefs.edit().remove(key).apply()else prefs.edit().putBoolean(key, on).apply()
        if (on == true && !w.ready)w.mode = "Handwriting"
    }
    fun toggle() {
        val note = w.book?.id ?: return
        val next = !enabled(note)
        configure(next, if (overrideFor(note) == null)null else note)
        if (next && !w.tools.kind.isWriting() && w.ready)w.choose(Tool.Pen)
    }
    fun clear() {
        (pending.keys + tasks.keys + failed.keys).forEach { cancel(it) }
    }
    fun cancel(pid: String) {
        begin(pid)
        pending.remove(pid)
        failed.remove(pid)
    }
    fun begin(pid: String) {
        w.cancelClassifier(pid)
        stopText(pid)
    }
    private fun stopText(pid: String) {
        tasks.remove(pid)?.cancel()
        reading.remove(pid)
    }
    fun message(pid: String) = when {
        reading[pid] == true -> "Reading handwriting…"
        failed.containsKey(pid) -> "Ink kept · Tap to retry"
        else -> ""
    }
    fun retry(bid: String, pid: String) {
        val ids = failed[pid] ?: return
        if (reading[pid] != true)start(bid, pid, ids, false)
    }
    fun append(bid: String, pid: String, m: Mark) {
        if (!enabled(bid) || !w.ready || !m.tool.isWriting())return
        val ids = pending.getOrPut(pid) { linkedSetOf() }
        ids.add(m.id)
        start(bid, pid, ids.toSet(), true)
    }
    fun selection(bid: String, pid: String, marks: List<Mark>) {
        val ids = marks.filter { it.tool.isWriting() }.map { it.id }.toSet()
        if (ids.isEmpty()) {
            w.notify("Select handwriting first")
            return
        }
        cancel(pid)
        start(bid, pid, ids, false)
    }
    private fun start(bid: String, pid: String, ids: Set<String>, auto: Boolean) {
        stopText(pid)
        val job = w.viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                if (auto)delay(delayMs.toLong())
                val page = w.books.find { it.id == bid && !it.trash }?.pages?.find { it.id == pid } ?: return@launch
                val marks = page.marks.filter { it.id in ids && it.tool.isWriting() }
                if (marks.isEmpty()) {
                    failed.remove(pid)
                    return@launch
                }
                reading[pid] = true
                val lines = convertLines(requireNotNull(w.engine), marks, w.linear, if (auto)page.marks.lastOrNull { it.runs.isNotEmpty() } else null)
                ensureActive()
                if (tasks[pid] !== coroutineContext.job || auto && !enabled(bid))return@launch
                w.modify(bid, pid) { current ->
                    // Never replace a stroke deleted, transformed or undone in another window.
                    if (current.marks.filter { it.id in ids } != marks || lines.previous != null && lines.previous !in current.marks) {
                        current
                    } else {
                        current.change(current.marks.filterNot { it.id in ids || it.id == lines.previous?.id } + lines.output)
                    }
                }
                if (!auto && w.page?.id == pid)w.selected = w.selected - ids
                if (failed[pid] == ids)failed.remove(pid)
            } catch (e: TimeoutCancellationException) {
                if (isActive)failed[pid] = ids
            } catch (e: CancellationException) {
                // A cancelled model task can still have an active parent job.
                if (isActive)failed[pid] = ids else throw e
            } catch (e: Exception) {
                if (isActive)failed[pid] = ids
            } finally {
                if (tasks[pid] === coroutineContext.job) {
                    tasks.remove(pid)
                    reading.remove(pid)
                    pending.remove(pid)
                }
            }
        }
        tasks[pid] = job
        job.start()
    }
}

data class Conversion(val output: List<Mark>, val previous: Mark?)

suspend fun convertLines(engine: HandwritingRecognizer, marks: List<Mark>, math: Boolean, previous: Mark? = null): Conversion {
    val output = mutableListOf<Mark>()
    var context = ""
    var joined: Mark? = null
    for (line in wordLines(marks)) {
        val start = line.first().bounds
        val head = line.first().marks.first()
        val tokens = mutableListOf<Pair<String, Box>>()
        if (output.isEmpty() && previous != null && previous.angle == 0f && previous.runs.isNotEmpty()) {
            val old = previous.box
            val em = old.bottom - old.top
            if (start.left - old.right in 0f..(em * 3f) && kotlin.math.abs(old.cy - start.cy) < em * .65f && head.time - previous.updated in 0L..30000L) {
                joined = previous
                tokens.addAll(previous.pageWords())
                context = previous.text + " "
            }
        }
        for (word in line) {
            currentCoroutineContext().ensureActive()
            val sample = word.marks.map { m -> m.dots.map { Point(it.x, it.y, it.t) } }
            val raw = withTimeout(12000) { engine.recognize(sample, context.takeLast(128)) }
            val value = raw.trim().replace(Regex("\\s+"), " ")
            check(value.isNotEmpty())
            val text = if (math)value.split(" ").joinToString(" ") { normalize(it) } else value
            tokens.add(text to word.bounds)
            context = (context + text + " ").takeLast(128)
        }
        output.add(fittedLine(tokens, if (output.isEmpty())joined ?: head else head).copy(updated = now()))
    }
    check(output.isNotEmpty())
    return Conversion(output, joined)
}
