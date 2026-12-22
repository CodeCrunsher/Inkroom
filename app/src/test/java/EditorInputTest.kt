package studio.paper.app

import android.os.Looper
import android.view.InputDevice
import android.view.MotionEvent
import android.view.MotionEvent.*
import java.util.concurrent.TimeUnit
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

data class Contact(val id: Int, val type: Int, val x: Float, val y: Float)
fun pen(x: Float, y: Float) = Contact(1, TOOL_TYPE_STYLUS, x, y)
private fun finger(x: Int, y: Int, id: Int = 0) = Contact(id, TOOL_TYPE_FINGER, x.toFloat(), y.toFloat())

fun Sheet.motion(action: Int, time: Long, vararg pointers: Contact, button: Int = 0, flags: Int = 0) {
    val props = pointers.map { p ->
        PointerProperties().apply {
            id = p.id
            toolType = p.type
        }
    }.toTypedArray()
    val coords = pointers.map { p ->
        PointerCoords().apply {
            x = p.x
            y = p.y
            pressure = .6f
            size = .1f
        }
    }.toTypedArray()
    val source = if (pointers.any { it.type != TOOL_TYPE_FINGER })InputDevice.SOURCE_STYLUS else InputDevice.SOURCE_TOUCHSCREEN
    val e = MotionEvent.obtain(0L, time, action, pointers.size, props, coords, 0, button, 1f, 1f, 0, 0, source, flags)
    try {
        if (e.actionMasked in listOf(ACTION_HOVER_ENTER, ACTION_HOVER_EXIT))onHoverEvent(e) else assertTrue(dispatchTouchEvent(e))
    } finally {
        e.recycle()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h850dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditorInputTest {
    private fun sheet(width: Int = 1000) = Sheet(RuntimeEnvironment.getApplication(), Vault(RuntimeEnvironment.getApplication())).apply {
        layout(0, 0, width, 650)
        commit = { marks, _ -> page = page.change(marks) }
    }
    private fun waitMs(time: Long) = Shadows.shadowOf(Looper.getMainLooper()).idleFor(time, TimeUnit.MILLISECONDS)
    private fun workspace(engine: Answers): Workspace {
        val w = Workspace(RuntimeEnvironment.getApplication())
        for (i in 1..150) {
            waitMs(20)
            if (w.loaded)break
            Thread.sleep(20)
        }
        assertTrue(w.loaded)
        waitMs(50)
        w.newNote("Test", listOf(Page(), Page()))
        w.engine = engine
        w.ready = true
        w.live.configure(true)
        w.live.setPause(650)
        return w
    }

    private fun Sheet.scroll() {
        motion(ACTION_DOWN, 1, finger(120, 300))
        motion(ACTION_MOVE, 10, finger(120, 200))
        motion(ACTION_UP, 15, finger(120, 200))
    }

    @Test fun penTakesOverScrollAndPalmCannotStartInk() {
        val s = sheet()
        assertTrue(s.tools.stylus)
        val palm = finger(30, 230)
        val tip = pen(100f, 200f)
        s.motion(ACTION_DOWN, 1, finger(30, 300))
        s.motion(ACTION_MOVE, 10, palm)
        s.motion(ACTION_POINTER_DOWN or 256, 20, palm, tip)
        s.motion(ACTION_MOVE, 30, finger(500, 500), pen(140f, 230f))
        s.motion(ACTION_POINTER_UP, 40, palm, tip)
        s.motion(ACTION_UP, 50, pen(150f, 245f))
        assertEquals(Box(100f, 270f, 150f, 315f), s.page.marks.single().box)
        s.motion(ACTION_DOWN, 60, tip)
        s.motion(ACTION_POINTER_DOWN or 256, 65, tip, palm)
        s.motion(ACTION_POINTER_UP, 70, tip, palm)
        s.motion(ACTION_MOVE, 80, finger(80, 20))
        s.motion(ACTION_UP, 90, palm)
        assertEquals(2, s.page.marks.size)
        s.motion(ACTION_DOWN, 100, tip)
        s.motion(ACTION_UP, 110, tip, flags = FLAG_CANCELED)
        assertEquals(2, s.page.marks.size)
        s.motion(ACTION_DOWN, 115, tip, button = BUTTON_STYLUS_PRIMARY)
        s.motion(ACTION_UP, 120, tip)
        assertTrue(s.page.marks.isEmpty())
        s.motion(ACTION_DOWN, 125, tip)
        s.motion(ACTION_UP, 130, tip)
        assertEquals(Tool.Pen, s.page.marks.single().tool)
        val rubber = tip.copy(type = TOOL_TYPE_ERASER)
        s.motion(ACTION_DOWN, 135, rubber)
        s.motion(ACTION_UP, 140, rubber)
        assertTrue(s.page.marks.isEmpty())
    }

    @Test fun hoverSplitAndTwoFingerNavigation() {
        val a = sheet()
        val b = sheet(500)
        b.penPresence = a.penPresence
        a.motion(ACTION_HOVER_ENTER, 1, pen(80f, 80f))
        b.scroll()
        a.motion(ACTION_HOVER_EXIT, 20, pen(80f, 80f))
        b.motion(ACTION_DOWN, 25, pen(100f, 100f))
        b.motion(ACTION_UP, 35, pen(110f, 110f))
        assertEquals(Box(200f, 200f, 220f, 220f), b.page.marks.single().box)
        for (tool in Tool.entries) {
            a.tools = ToolState(kind = tool)
            a.scroll()
            a.reset()
        }
        assertTrue(a.page.marks.isEmpty())
        a.tools = ToolState(stylus = false)
        a.motion(ACTION_DOWN, 40, finger(200, 300))
        a.motion(ACTION_POINTER_DOWN or 256, 45, finger(200, 300), finger(400, 300, 2))
        a.motion(ACTION_MOVE, 50, finger(100, 200), finger(500, 200, 2))
        a.motion(ACTION_POINTER_UP or 256, 55, finger(100, 200), finger(500, 200, 2))
        a.motion(ACTION_UP, 60, finger(100, 200))
        assertTrue(a.page.marks.isEmpty())
        a.motion(ACTION_DOWN, 65, finger(300, 200))
        a.motion(ACTION_UP, 75, finger(400, 300))
        assertEquals(Box(300f, 300f, 350f, 350f), a.page.marks.single().box)
    }

    @Test fun zoomScrollAndUndoDuringConversion() {
        val engine = Answers("word").apply { latency = 250 }
        val w = workspace(engine)
        val s = sheet()
        s.page = w.page!!
        s.onWriting = { w.live.begin(s.page.id) }
        s.commit = { marks, m ->
            w.stroke(w.bookId, s.page.id, marks, m)
            s.page = w.page!!
        }
        s.changeZoom(2f)
        s.scroll()
        s.motion(ACTION_DOWN, 50, pen(100f, 125f))
        s.motion(ACTION_UP, 80, pen(200f, 225f))
        val ink = w.page!!.marks.single()
        assertEquals(Box(300f, 275f, 350f, 325f), ink.box)
        waitMs(660)
        assertEquals(1, engine.samples.size)
        s.scroll()
        s.changeZoom(1.25f)
        waitMs(300)
        val text = w.page!!.marks.single()
        assertEquals("word", text.text)
        assertEquals(ink.box, text.box)
        assertEquals(ink.box, text.pageWords().single().second)
        val backup = java.io.ByteArrayOutputStream()
        w.v.backup(listOf(w.book!!), backup)
        assertEquals(text.runs, w.v.restore(backup.toByteArray().inputStream()).single().pages.first().marks.single().runs)
        s.reset()
        w.undo()
        assertEquals(ink, w.page!!.marks.single())
        w.undo(true)
        assertEquals(text, w.page!!.marks.single())
        w.live.close()
    }

    private fun Workspace.write(m: Mark, p: Page = page!!) {
        live.begin(p.id)
        stroke(bookId, p.id, p.marks + m, m)
    }

    @Test fun threePausesToggleAndRetry() {
        val model = Answers("one", "two", "three", "", "four")
        val w = workspace(model)
        w.live.setPause(10)
        assertEquals(300, w.live.delayMs)
        w.live.setPause(3000)
        assertEquals(2000, w.live.delayMs)
        w.live.setPause(650)
        w.write(letter(10))
        waitMs(600)
        assertTrue(model.samples.isEmpty())
        waitMs(70)
        assertEquals("one", w.page!!.marks.single().text)
        w.write(letter(10, 145))
        waitMs(700)
        w.write(letter(10, 190))
        w.live.toggle()
        w.write(letter(10, 235))
        waitMs(800)
        assertEquals(2, model.samples.size)
        w.live.toggle()
        w.write(letter(10, 280))
        waitMs(700)
        assertEquals(listOf("one", "two", "", "", "three"), w.page!!.marks.map { it.text })
        assertEquals(listOf(100f, 145f, 280f), model.samples.map { it.single().first().y })
        w.write(letter(10, 325))
        waitMs(700)
        val pid = w.page!!.id
        assertTrue(w.live.message(pid).contains("retry"))
        assertEquals(Tool.Pen, w.page!!.marks.last().tool)
        w.live.retry(w.bookId, pid)
        waitMs(10)
        assertEquals("four", w.page!!.marks.last().text)
        assertEquals("", w.live.message(pid))
        w.live.configure(false, w.bookId)
        assertTrue(w.live.defaultOn)
        assertFalse(w.live.enabled(w.bookId))
        w.live.configure(null, w.bookId)
        assertTrue(w.live.enabled(w.bookId))
        w.live.close()
    }

    @Test fun twoPanesAndStaleCompletions() {
        val model = Answers("left", "right", "new").apply { latency = 200 }
        val w = workspace(model)
        w.write(letter(10))
        w.split(w.book)
        w.write(letter(20), w.book!!.pages[1])
        waitMs(900)
        assertEquals(listOf("left", "right"), w.book!!.pages.map { it.marks.single().text })
        w.write(letter(20, 180))
        waitMs(700)
        w.go(1)
        waitMs(250)
        assertEquals(Tool.Pen, w.book!!.pages.first().marks.last().tool)
        w.write(letter(20, 220))
        waitMs(700)
        w.write(letter(32, 220))
        waitMs(900)
        assertEquals(2, model.samples.last().size)
        assertEquals("new", w.page!!.marks.last().text)
        w.live.close()
    }

    @Test fun timeoutAndTwoWindows() {
        val slow = Answers("late").apply { latency = 15000 }
        val first = workspace(slow)
        val second = workspace(Answers("manual"))
        second.open(first.book!!)
        first.write(letter(22))
        waitMs(13000)
        val pid = first.page!!.id
        assertTrue(first.live.message(pid).contains("retry"))
        assertEquals(Tool.Pen, first.page!!.marks.single().tool)
        first.live.retry(first.bookId, pid)
        second.live.configure(false, first.bookId)
        waitMs(16000)
        assertFalse(first.live.enabled(first.bookId))
        assertEquals("", first.live.message(pid))
        second.live.selection(first.bookId, pid, first.page!!.marks)
        waitMs(50)
        assertEquals("manual", first.page!!.marks.single().text)
        first.undo()
        assertEquals(Tool.Pen, second.page!!.marks.single().tool)
        first.live.close()
        second.live.close()
    }
}
