package studio.paper.app

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract as DC
import android.provider.DocumentsContract.Document as D
import kotlinx.coroutines.*

data class RemoteNote(val id: String, val stamp: Long, val uri: Uri)
private fun folderNotes(cr: ContentResolver, tree: Uri): Map<String, RemoteNote> {
    val children = DC.buildChildDocumentsUriUsingTree(tree, DC.getTreeDocumentId(tree))
    val pattern = Regex("Inkroom-([a-zA-Z0-9_-]{1,90})-([0-9]{1,16})[.]zip")
    val notes = mutableMapOf<String, RemoteNote>()
    requireNotNull(cr.query(children, arrayOf(D.COLUMN_DISPLAY_NAME, D.COLUMN_DOCUMENT_ID), null, null, null)).use { c ->
        while (c.moveToNext()) {
            val (id, time) = pattern.matchEntire(c.getString(0).orEmpty())?.destructured ?: continue
            if ((notes[id]?.stamp ?: 0) < time.toLong())notes[id] = RemoteNote(id, time.toLong(), DC.buildDocumentUriUsingTree(tree, c.getString(1)))
        }
    }
    return notes
}
fun Workspace.syncFolder() {
    val path = prefs.getString("sync", null) ?: return
    val tree = Uri.parse(path)
    val cr = v.context.contentResolver
    job("Syncing notes") {
        val remote = withContext(Dispatchers.IO) { folderNotes(cr, tree) }
        val parent = DC.buildDocumentUriUsingTree(tree, DC.getTreeDocumentId(tree))
        var count = 0
        val local = books.toList()
        for (id in (remote.keys + local.map { it.id }).distinct()) {
            val note = local.find { it.id == id }
            if (note?.trash == true)continue
            val key = "common.$path.$id"
            val last = prefs.getLong(key, 0)
            val other = remote[id]
            if (other != null && other.stamp != last && other.stamp != note?.modified) {
                val incoming = withContext(Dispatchers.IO) {
                    requireNotNull(cr.openInputStream(other.uri)).use { v.restore(it, true) }.single()
                }
                require(incoming.id == id && incoming.modified == other.stamp && !incoming.trash)
                val current = books.find { it.id == id }
                if (current != null && current.modified != last) {
                    replace(incoming.duplicate().copy(title = incoming.title + " · conflict copy"))
                    notify("Both versions kept for " + current.title)
                } else {
                    replace(incoming, false)
                    prefs.edit().putLong(key, other.stamp).apply()
                    count++
                    continue
                }
            }
            if (note == null)continue
            if (note.modified != other?.stamp) {
                val filename = "Inkroom-" + note.id + "-" + note.modified + ".zip"
                withContext(Dispatchers.IO) {
                    val uri = requireNotNull(DC.createDocument(cr, parent, "application/zip", filename))
                    try {
                        requireNotNull(cr.openOutputStream(uri, "w")).use { v.backup(listOf(note), it) }
                    } catch (e: Exception) {
                        runCatching { DC.deleteDocument(cr, uri) }
                        throw e
                    }
                }
                count++
            }
            prefs.edit().putLong(key, note.modified).apply()
        }
        notify("Sync finished · $count updates")
    }
}
