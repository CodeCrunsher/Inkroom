package studio.paper.app

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import studio.paper.core.recognition.HandwritingRecognizer
import studio.paper.core.recognition.Writing

class Answers(vararg answers: String) : HandwritingRecognizer {
    private val words = answers.iterator()
    val contexts = mutableListOf<String>()
    val samples = mutableListOf<Writing>()
    var latency = 0L
    override suspend fun ready() = true
    override suspend fun download() = Unit
    override suspend fun recognize(strokes: Writing, preContext: String): String {
        contexts.add(preContext)
        samples.add(strokes)
        delay(latency)
        return words.next()
    }
}

fun letter(x: Int, y: Int = 100, t: Long = 1, width: Int = 10, height: Int = 24) = Mark(Tool.Pen, listOf(Dot(x.toFloat(), y.toFloat(), t), Dot((x + width).toFloat(), (y + height).toFloat(), t + 30)))

class WordLayoutTest {
    @Test fun oneLine() = runBlocking {
        val model = Answers("Go", "home,", "now!")
        val marks = listOf(letter(10), letter(22, t = 50), letter(52, t = 105, width = 47), letter(100, 120, 142, 2, 5), letter(120, t = 190, width = 31))
        val result = convertLines(model, marks, false).output.single()
        assertEquals("Go home, now!", result.text)
        assertEquals(listOf("", "Go ", "Go home, "), model.contexts)
        assertEquals(listOf(2, 2, 1), model.samples.map { it.size })
        assertEquals(listOf(10f, 52f, 120f), result.pageWords().map { it.second.left })
        assertEquals(Box(10f, 100f, 151f, 125f), result.box)
    }

    @Test fun twoLines() = runBlocking {
        val model = Answers("Take", "notes", "Every", "day")
        val result = convertLines(model, listOf(letter(10), letter(41), letter(10, 145), letter(44, 145)), false).output
        assertEquals(listOf("Take notes", "Every day"), result.map { it.text })
        assertEquals(listOf(124f, 169f), result.map { it.box.bottom })
        assertEquals("Take notes ", model.contexts[2])
    }

    @Test fun equation() = runBlocking {
        val model = Answers("12", "+", "7", "=", "19")
        val marks = listOf(letter(10), letter(22), letter(50, 106, width = 15, height = 12), letter(82), letter(110, 108, width = 13, height = 0), letter(110, 116, width = 13, height = 0), letter(140), letter(152))
        val result = convertLines(model, marks, true).output.single()
        assertEquals("12 + 7 = 19", result.text)
        assertEquals(listOf(10f, 50f, 82f, 110f, 140f), result.pageWords().map { it.second.left })
        assertEquals(Box(110f, 108f, 123f, 116f), result.pageWords()[3].second)
    }

    @Test fun tightGapsAndContinuation() = runBlocking {
        val engine = Answers("in", "a", "row")
        val first = convertLines(engine, listOf(letter(10), letter(22, t = 60), letter(35, t = 300)), false).output.single()
        assertEquals("in a", first.text)
        val next = convertLines(engine, listOf(letter(52)), false, first)
        assertEquals("in a row", next.output.single().text)
        assertEquals("in a ", engine.contexts.last())
        assertEquals(first.pageWords(), next.output.single().pageWords().take(2))
    }
}
