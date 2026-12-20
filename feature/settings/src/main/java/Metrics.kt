package studio.paper.feature.settings

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.MotionEvent
import android.view.Window
import androidx.annotation.RequiresApi
import kotlin.math.ceil

fun percentile95(samples: List<Long>): Double? {
    if (samples.isEmpty()) return null
    return samples.sorted()[ceil(samples.size * .95).toInt() - 1] / 1_000_000.0
}

class Metrics {
    private val times = ArrayDeque<Long>()
    private var active = false
    private var latest = "Waiting for pen input"
    private var high = 0f
    private var low = Float.MAX_VALUE
    private var hovered = false
    private var pressed = false
    private var missed = 0
    private var seenTip = false
    private var seenEraser = false
    private var measurement = 0L

    fun observe(event: MotionEvent) {
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_CANCEL) active = false
        for (i in 0 until event.pointerCount) {
            val type = event.getToolType(i)
            if (type != MotionEvent.TOOL_TYPE_STYLUS && type != MotionEvent.TOOL_TYPE_ERASER) continue
            seenTip = seenTip || type == MotionEvent.TOOL_TYPE_STYLUS
            seenEraser = seenEraser || type == MotionEvent.TOOL_TYPE_ERASER
            val hover = action == MotionEvent.ACTION_HOVER_MOVE || action == MotionEvent.ACTION_HOVER_ENTER
            hovered = hovered || hover
            val barrel = event.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY) != 0
            pressed = pressed || barrel
            if (event.actionIndex == i) {
                when (action) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> active = true
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> active = false
                }
            }
            if (active) {
                val pressure = event.getPressure(i)
                high = maxOf(pressure, high)
                low = minOf(pressure, low)
            }
            if (event.eventTime - measurement > 75 || action != MotionEvent.ACTION_MOVE) {
                val tilt = if (event.device?.getMotionRange(MotionEvent.AXIS_TILT) == null) {
                    "unreported"
                } else {
                    "%.1f°".format(Math.toDegrees(event.getAxisValue(MotionEvent.AXIS_TILT, i).toDouble()))
                }
                latest = "Pressure %.3f  ·  Tilt %s  ·  Button %s".format(event.getPressure(i), tilt, if (barrel) "down" else "up")
                measurement = event.eventTime
            }
        }
    }

    @RequiresApi(24)
    fun listen(window: Window): () -> Unit {
        val listener = Window.OnFrameMetricsAvailableListener { _, frame, dropped ->
            if (active) {
                val ns = frame.getMetric(FrameMetrics.TOTAL_DURATION)
                if (ns > 0) {
                    if (times.size == 2000) times.removeFirst()
                    times.addLast(ns)
                }
                missed += dropped
            }
        }
        window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
        return { window.removeOnFrameMetricsAvailableListener(listener) }
    }

    fun report(): String = buildString {
        fun flag(value: Boolean) = if (value) "seen" else "—"
        appendLine("Stylus ${flag(seenTip)}   ·   Eraser ${flag(seenEraser)}")
        appendLine("Hover ${flag(hovered)}   ·   Barrel ${flag(pressed)}")
        appendLine(latest)
        if (low <= high) appendLine("Contact range %.3f – %.3f".format(low, high))
        append(
            if (Build.VERSION.SDK_INT < 24) {
                "Frame metrics require API 24"
            } else {
                percentile95(times)?.let { "Frame p95 %.2f ms · %d frames · %d missed reports".format(it, times.size, missed) }
                    ?: "Frame p95 · write with a stylus to measure"
            }
        )
    }
}
