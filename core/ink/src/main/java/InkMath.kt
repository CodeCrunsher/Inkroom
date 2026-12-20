package studio.paper.app

import kotlin.math.*

val shapes = setOf(Tool.Rect, Tool.Oval, Tool.Line, Tool.Arrow)
val drawing = Tool.entries.takeWhile { it != Tool.Erase }
fun shapeDots(kind: Tool, a: Dot, b: Dot): List<Dot> {
    val dx = b.x - a.x
    val dy = b.y - a.y
    return when (kind) {
        Tool.Rect -> listOf(a, Dot(b.x, a.y), b, Dot(a.x, b.y), a)
        Tool.Oval -> List(73) { i ->
            val r = i * PI.toFloat() / 36
            Dot(a.x + dx * (1 + cos(r)) / 2, a.y + dy * (1 + sin(r)) / 2)
        }
        Tool.Arrow -> {
            val angle = atan2(dy, dx)
            val l = min(22f, hypot(dx, dy) * .34f)
            fun end(t: Float) = Dot(b.x - l * cos(angle + t), b.y - l * sin(angle + t))
            listOf(a, b, end(.5f), b, end(-.5f))
        }
        else -> listOf(a, b)
    }
}
fun inPolygon(p: Dot, points: List<Dot>): Boolean {
    var inside = false
    var j = points.lastIndex
    for (i in points.indices) {
        val a = points[i]
        val b = points[j]
        if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x)inside = !inside
        j = i
    }
    return inside
}
fun distance(p: Dot, q: Dot) = hypot(p.x - q.x, p.y - q.y)
fun interpolate(a: Dot, b: Dot, step: Float): List<Dot> {
    val n = ceil(distance(a, b) / step).toInt().coerceIn(1, 2000)
    return (1..n).map {
        val t = it.toFloat() / n
        Dot(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.t + ((b.t - a.t) * t).toLong(), a.pressure + (b.pressure - a.pressure) * t, a.tilt + (b.tilt - a.tilt) * t)
    }
}
class Grid(marks: List<Mark>) {
    private val buckets = mutableMapOf<Pair<Int, Int>, MutableList<Mark>>()
    private val long = mutableListOf<Mark>()
    init {
        marks.forEach { m ->
            val b = m.box
            if ((b.right - b.left + 100) * (b.bottom - b.top + 100) > 2000000) {
                long.add(m)
            } else {
                for (x in (b.left / 100).toInt()..(b.right / 100).toInt()) {
                    for (y in (b.top / 100).toInt()..(b.bottom / 100).toInt()) {
                        buckets.getOrPut(x to y) { mutableListOf() }.add(m)
                    }
                }
            }
        }
    }
    fun near(p: Dot, pad: Float): Set<Mark> = buildSet {
        addAll(long)
        for (x in ((p.x - pad) / 100).toInt()..((p.x + pad) / 100).toInt())for (y in ((p.y - pad) / 100).toInt()..((p.y + pad) / 100).toInt())addAll(buckets[x to y].orEmpty())
    }
}
fun erase(marks: List<Mark>, trace: List<Dot>, radius: Float, partial: Boolean): List<Mark> {
    val grid = Grid(marks)
    val centers = mutableListOf(trace.first())
    trace.zipWithNext().forEach { (a, b) -> centers.addAll(interpolate(a, b, radius * .75f)) }
    val hits = mutableMapOf<String, MutableList<Dot>>()
    centers.forEach { p -> grid.near(p, radius + 36).forEach { m -> if (m.box.contains(p.x, p.y, radius + m.size / 2))hits.getOrPut(m.id) { mutableListOf() }.add(p) } }
    return marks.flatMap { m ->
        val test = hits[m.id] ?: return@flatMap listOf(m)
        if (m.isText || m.tool == Tool.Image)return@flatMap emptyList()
        val chunks = mutableListOf<Mark>()
        var changed = false
        val points = mutableListOf<Dot>()
        fun finish() {
            if (points.isNotEmpty()) {
                chunks += m.copy(dots = points.toList(), id = uid(), updated = now())
                points.clear()
            }
        }
        for (i in m.dots.indices) {
            val pts = if (i == 0)listOf(m.first)else interpolate(m.dots[i - 1], m.dots[i], radius * .6f)
            for (p in pts) {
                if (test.any { distance(it, p) <= radius + m.size * .5f }) {
                    if (!partial)return@flatMap emptyList()
                    changed = true
                    finish()
                } else {
                    points.add(p)
                }
            }
        }
        finish()
        if (changed)chunks else listOf(m)
    }
}
