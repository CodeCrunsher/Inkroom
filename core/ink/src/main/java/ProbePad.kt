package studio.paper.core.ink

import android.graphics.Matrix
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.brush.StockBrushes
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import studio.paper.core.recognition.Point
import studio.paper.core.recognition.Writing

@Composable
fun ProbePad(modifier: Modifier, stylusOnly: Boolean, reset: Int, update: (Writing) -> Unit) {
    val renderer = remember { CanvasStrokeRenderer.create() }
    val identity = remember { Matrix() }
    val brush = remember { Brush.createWithColorIntArgb(StockBrushes.pressurePen(), 0xFF154941.toInt(), 6f, .1f) }
    val dry = remember(reset) { mutableStateListOf<Stroke>() }
    val points = remember(reset) { mutableListOf<List<Point>>() }

    Box(
        modifier.clipToBounds().background(Color(0xFFFFFEF9))
            .semantics { contentDescription = "Temporary handwriting test area" }
            .pointerInput(stylusOnly) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (stylusOnly) event.changes.filter { it.type != PointerType.Stylus }.forEach { it.consume() }
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            dry.forEach { renderer.draw(drawContext.canvas.nativeCanvas, it, identity) }
        }
        InProgressStrokes(defaultBrush = if (dry.size < 100) brush else null) { finished ->
            dry.addAll(finished)
            finished.forEach { stroke ->
                val batch = stroke.inputs
                val start = maxOf(SystemClock.uptimeMillis() - batch.getDurationMillis(), (points.lastOrNull()?.lastOrNull()?.timeMs ?: 0) + 1)
                if (batch.size > 0) {
                    points.add(
                        List(batch.size) { index ->
                            val point = batch[index]
                            Point(point.x, point.y, start + point.elapsedTimeMillis)
                        }
                    )
                }
            }
            update(points.toList())
        }
    }
}
