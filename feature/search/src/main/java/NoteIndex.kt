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

    @Synchronized fun put(b: Book) {
        sql("BEGIN")
        try {
            sql("DELETE FROM notes WHERE book=?", b.id)
            b.pages.forEach { p -> sql("INSERT INTO notes VALUES (?,?,?)", b.id, p.id, "${b.title} ${b.folder} ${b.tags} ${p.content}") }
            sql("COMMIT")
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
