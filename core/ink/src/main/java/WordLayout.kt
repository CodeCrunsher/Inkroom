package studio.paper.app

import kotlin.math.*

fun Tool.isWriting() = this in drawing && this != Tool.Light

data class InkWord(val marks: List<Mark>) {
    val bounds = Box(marks.minOf { it.box.left }, marks.minOf { it.box.top }, marks.maxOf { it.box.right }, marks.maxOf { it.box.bottom })
}

private fun List<Float>.median(): Float = if (isEmpty())0f else sorted()[size / 2]
private val Mark.height get() = box.bottom - box.top
private val Mark.width get() = box.right - box.left

/** Partition in page space. Small detached components are assigned after the body strokes. */
fun wordLines(input: List<Mark>): List<List<InkWord>> {
    val marks = input.filter { it.tool.isWriting() }
    if (marks.isEmpty())return emptyList()
    val height = marks.map { it.height }.filter { it > 1f }.median().takeIf { it > 0 }
        ?: marks.map { it.width }.median().coerceAtLeast(2f)
    class Row(val head: Mark) {
        val parts = mutableListOf(head)
        var center = head.box.cy
        var count = 1
        var lineHeight = head.height.coerceAtLeast(height * .5f)
        fun add(m: Mark) {
            parts.add(m)
            if (m.height >= .55f * lineHeight) {
                count++
                center += (m.box.cy - center) / count
                lineHeight += (m.height - lineHeight) / count
            }
        }
    }
    val rows = mutableListOf<Row>()
    for (m in marks.sortedByDescending { it.height }) {
        val best = rows.minByOrNull { abs(it.center - m.box.cy) }
        val distance = best?.let { abs(it.center - m.box.cy) } ?: Float.MAX_VALUE
        if (best == null || distance > max(best.lineHeight, height * .65f) * .73f)rows.add(Row(m))else best.add(m)
    }
    return rows.sortedBy { it.center }.map { row ->
        val ordered = row.parts.sortedBy { it.box.left }
        val em = row.parts.map { it.height }.filter { it > height * .28f }.median().takeIf { it > 0 } ?: height
        val letter = row.parts.map { it.width }.filter { it in (em * .18f)..(em * 1.25f) }.median().takeIf { it > 0 } ?: em * .6f
        val threshold = (em * .22f + letter * .22f).coerceIn(em * .29f, em * .43f)
        val words = mutableListOf<MutableList<Mark>>()
        var right = Float.NEGATIVE_INFINITY
        var end = 0L
        for (m in ordered) {
            val gap = m.box.left - right
            val pause = if (end > 0L)m.first.t - end else 0L
            if (words.isEmpty() || gap >= threshold || gap > em * .07f && pause >= 185L) {
                words.add(mutableListOf())
                end = 0L
            }
            words.last().add(m)
            right = max(right, m.box.right)
            end = max(end, m.last.t)
        }
        words.map { InkWord(it.sortedBy { m -> m.first.t }) }
    }
}

fun fittedLine(tokens: List<Pair<String, Box>>, ink: Mark): Mark {
    val left = tokens.minOf { it.second.left }
    val top = tokens.minOf { it.second.top }
    val runs = tokens.map { (value, b) ->
        WordRun(value, b.left - left, b.top - top, (b.right - b.left).coerceAtLeast(.1f), (b.bottom - b.top).coerceAtLeast(.1f))
    }
    return Mark(Tool.Text, listOf(Dot(left, top)), ink.color, runs.maxOf { it.baseline }, tokens.joinToString(" ") { it.first }, time = ink.time, runs = runs)
}

fun Mark.pageWords() = runs.map { it.value to Box(first.x + it.x, first.y + it.y, first.x + it.x + it.width, first.y + it.baseline) }
