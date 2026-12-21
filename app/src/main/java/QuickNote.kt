package studio.paper.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

class QuickWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val intent = Intent(context, MainActivity::class.java).setAction("android.intent.action.CREATE_NOTE").addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        val launch = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val view = RemoteViews(context.packageName, R.layout.quick_widget)
        view.setOnClickPendingIntent(R.id.write, launch)
        ids.forEach { manager.updateAppWidget(it, view) }
    }
}

@Composable fun LockedPad(a: MainActivity, w: Workspace) {
    var note by remember { mutableStateOf(Book("Quick note")) }
    var eraser by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton({ eraser = !eraser }) { Text(if (eraser)"Pen" else "Eraser") }
            Spacer(Modifier.weight(1f))
            Text("Quick note")
            Spacer(Modifier.weight(1f))
            TextButton({ a.finishAndRemoveTask() }) { Text("Done") }
        }
        AndroidView(factory = { Sheet(it, w.v) }, modifier = Modifier.weight(1f).fillMaxWidth(), update = { s ->
            s.update(note.pages.first(), if (eraser)ToolState(Tool.Erase, width = 32f, stylus = w.tools.stylus)else ToolState(stylus = w.tools.stylus), emptySet(), emptyList())
            s.commit = { list, _ ->
                val page = note.pages.first().change(list)
                note = note.copy(pages = listOf(page), modified = now())
                s.page = page
                w.replace(note, false)
            }
        })
    }
}
