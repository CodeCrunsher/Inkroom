package studio.paper.app

import android.content.Context
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File

class NoteIndex(context: Context) {
    private val db = BundledSQLiteDriver().open(File(context.filesDir, "index.sqlite").path)
    init {
        sql("CREATE VIRTUAL TABLE IF NOT EXISTS notes USING fts5(book UNINDEXED, page UNINDEXED, content, tokenize='unicode61')")
    }
    private fun sql(q: String, vararg args: String) {
        db.prepare(q).use { s ->
            args.forEachIndexed { i, a -> s.bindText(i + 1, a) }
            s.step()
        }
    }

    private data class Entry(val revision: String, val body: String)
    private data class Snapshot(val header: String, val entries: Map<String, Entry>)
    private val recent = object : LinkedHashMap<String, Snapshot>(4, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Snapshot>?) = size > 4
    }

    @Synchronized fun put(b: Book) {
        val header = "${b.title} ${b.folder} ${b.tags}"
        val old = recent[b.id]?.takeIf { it.header == header }
        val entries = b.pages.associate { page ->
            page.id to (old?.entries?.get(page.id)?.takeIf { it.revision == page.revision } ?: Entry(page.revision, page.content))
        }
        val changed = entries.filter { (id, entry) -> old?.entries?.get(id)?.body != entry.body }
        val removed = old?.entries?.keys.orEmpty() - entries.keys
        if (old != null && changed.isEmpty() && removed.isEmpty()) {
            recent[b.id] = Snapshot(header, entries)
            return
        }
        sql("BEGIN")
        try {
            if (old == null) {
                sql("DELETE FROM notes WHERE book=?", b.id)
            } else {
                for (id in removed + changed.keys)sql("DELETE FROM notes WHERE book=? AND page=?", b.id, id)
            }
            changed.forEach { (id, entry) -> sql("INSERT INTO notes VALUES (?,?,?)", b.id, id, "$header ${entry.body}") }
            sql("COMMIT")
            recent[b.id] = Snapshot(header, entries)
        } catch (e: Throwable) {
            sql("ROLLBACK")
            throw e
        }
    }

    @Synchronized fun find(query: String): Map<String, String> {
        if (query.isBlank())return emptyMap()
        val results = linkedMapOf<String, String>()
        db.prepare("SELECT book,page FROM notes WHERE notes MATCH ? ORDER BY rank LIMIT 500").use { s ->
            s.bindText(1, query.trim().split(Regex("\\s+")).joinToString(" ") { "\"" + it.replace("\"", "\"\"") + "\"*" })
            while (s.step())if (s.getText(0) !in results)results[s.getText(0)] = s.getText(1)
        }
        return results
    }
}
