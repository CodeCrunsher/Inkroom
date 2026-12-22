package studio.paper.app

import android.graphics.*
import android.os.Looper
import android.view.View
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.io.*
import java.util.concurrent.TimeUnit
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h850dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SeedTest {
    private val vault get() = Vault(RuntimeEnvironment.getApplication())

    @Test fun bundle() {
        val v = vault
        val b = firstNote()
        v.save(b)
        val restored = v.load().first { it.id == b.id }
        assertEquals(b.pages.first().marks.size, restored.pages.first().marks.size)
        val out = ByteArrayOutputStream()
        v.backup(listOf(b), out)
        val clone = v.restore(out.toByteArray().inputStream()).single()
        val synced = v.restore(out.toByteArray().inputStream(), true).single()
        assertEquals(b.id, synced.id)
        assertEquals(b.modified, synced.modified)
        assertNotEquals(b.pages.first().id, synced.pages.first().id)
        assertNotEquals(b.id, clone.id)
        assertEquals(b.title, clone.title)
        assertEquals(b.pages.first().content, clone.pages.first().content)
    }

    @Test fun pdf() {
        val v = vault
        PDFBoxResourceLoader.init(v.context)
        val out = ByteArrayOutputStream()
        val line = fittedLine(listOf("First" to Box(100f, 430f, 218f, 465f), "page" to Box(264f, 430f, 365f, 470f)), letter(100))
        val p = Page(marks = listOf(line, Mark(Tool.Text, listOf(Dot(68f, 99f)), text = "Searchable note"), Mark(Tool.Line, listOf(Dot(200f, 300f), Dot(500f, 300f)))))
        exportPdf(v, listOf(p), out)
        File("build/searchable.pdf").writeBytes(out.toByteArray())
        File("build/expected.png").outputStream().use { snapshot(v, p, 1000).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val hash = v.ingest(out.toByteArray().inputStream())
        val body = inspect(v, p.copy(pdf = hash)).body
        assertTrue(body.contains("Searchable note"))
        assertTrue(body.contains("First") && body.contains("page"))
        assertTrue(pdfSearchPages(v, hash)[0].orEmpty().contains("Searchable note"))
    }

    @Test fun eraser() {
        val marks = listOf(Mark(Tool.Line, listOf(Dot(10f, 10f), Dot(90f, 10f))))
        val trace = listOf(Dot(50f, 10f))
        assertEquals(2, erase(marks, trace, 6f, true).size)
        assertTrue(erase(marks, trace, 6f, false).isEmpty())
    }

    @Test fun tablet() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val root = controller.get().window.decorView
        repeat(22) {
            Thread.sleep(40)
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(40, TimeUnit.MILLISECONDS)
            root.measure(View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(850, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, 1280, 850)
        }
        val img = Bitmap.createBitmap(1280, 850, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(img))
        File("build/tablet.png").outputStream().use { img.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val w = controller.get().w
        assertTrue(w.loaded)
        assertNotNull(w.sheet)
        fun step() {
            repeat(4) {
                Shadows.shadowOf(Looper.getMainLooper()).idleFor(50, TimeUnit.MILLISECONDS)
                root.draw(Canvas(img))
            }
        }
        for (panel in listOf("Pens", "Pages", "Settings", "Shapes", "Export", "Audio", "Assistant", "Note", "Paper", "Sign", "Type", "More", "Split", "Handwriting", "Insert")) {
            w.mode = panel
            step()
            w.mode = ""
            step()
        }
        w.newNote("Ink test")
        step()
        val sheet = w.sheet!!
        val start = android.os.SystemClock.uptimeMillis()
        fun touch(action: Int, x: Float, t: Long) {
            sheet.motion(action, start + t, pen(x, 180f))
        }
        touch(0, 100f, 0)
        touch(2, 150f, 15)
        touch(1, 190f, 30)
        assertEquals(1, w.page!!.marks.size)
        w.undo()
        assertTrue(w.page!!.marks.isEmpty())
        w.undo(true)
        assertEquals(1, w.page!!.marks.size)
        w.engine = object : studio.paper.core.recognition.HandwritingRecognizer {
            override suspend fun ready() = true
            override suspend fun download() = Unit
            override suspend fun recognize(strokes: studio.paper.core.recognition.Writing, preContext: String): String {
                assertEquals(2, strokes.size)
                return "Hello"
            }
        }
        w.ready = true
        w.live.configure(true)
        w.choose(Tool.Pen)
        step()
        touch(0, 210f, 60)
        touch(2, 250f, 80)
        touch(1, 270f, 100)
        step()
        touch(0, 272f, 120)
        touch(2, 330f, 145)
        touch(1, 350f, 160)
        step()
        assertEquals(3, w.page!!.marks.size)
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(900, TimeUnit.MILLISECONDS)
        assertEquals("Hello", w.page!!.content)
        assertEquals(2, w.page!!.marks.size)
        w.undo()
        assertEquals(3, w.page!!.marks.size)
        w.ready = false
        w.split(w.books.first())
        step()
        assertNotNull(w.secondary)
        w.split(null)
        w.choose(Tool.Text)
        w.editAt(Dot(65f, 55f))
        w.editText = "Blueberry"
        w.submitText()
        step()
        assertTrue(w.page!!.content.contains("Blueberry"))
        controller.pause().stop().destroy()
    }

    @Test fun largePdf() {
        val v = vault
        PDFBoxResourceLoader.init(v.context)
        val out = ByteArrayOutputStream()
        exportPdf(v, List(500) { Page() }, out)
        val hash = v.ingest(out.toByteArray().inputStream())
        com.tom_roush.pdfbox.pdmodel.PDDocument.load(v.asset(hash)).use { doc -> assertEquals(500, doc.numberOfPages) }
    }

    @Test fun picture() {
        val v = vault
        val img = Bitmap.createBitmap(120, 75, Bitmap.Config.ARGB_8888)
        img.eraseColor(Color.CYAN)
        val out = ByteArrayOutputStream()
        img.compress(Bitmap.CompressFormat.PNG, 100, out)
        val hash = v.ingest(out.toByteArray().inputStream())
        assertEquals(120, sampleImage(v.asset(hash)).width)
        assertEquals(Color.CYAN, snapshot(v, Page(image = hash), 100).getPixel(25, 20))
    }

    @Test fun signature() {
        val mark = Mark(Tool.Pen, listOf(Dot(10f, 20f), Dot(140f, 52f)))
        val placed = fittedSignature(listOf(mark), Dot(95f, 350f)).single()
        assertEquals(95f, placed.box.left, .001f)
        assertEquals(355f, placed.box.right, .001f)
        assertNotEquals(mark.id, placed.id)
    }

    @Test fun interruptedWrite() {
        val v = vault
        val b = firstNote()
        v.save(b)
        val original = File(v.root, b.id + "/manifest.json")
        val file = android.util.AtomicFile(original)
        val write = file.startWrite()
        write.write("partial".toByteArray())
        write.close()
        assertEquals(b.title, v.load().first { it.id == b.id }.title)
    }

    @Test fun traversal() {
        val out = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { z ->
            z.putNextEntry(java.util.zip.ZipEntry("../outside"))
            z.write(1)
            z.closeEntry()
        }
        assertTrue(runCatching { vault.restore(out.toByteArray().inputStream()) }.isFailure)
    }

    @Test fun index() {
        val index = NoteIndex(vault.context)
        val p = Page(script = "Calligraphy", indexed = "Zebra")
        val b = Book("Book", listOf(Page(), p))
        index.put(b)
        assertEquals(p.id, index.find("Callig")[b.id])
        assertEquals(p.id, index.find("Zebra")[b.id])
        val changed = p.change(listOf(Mark(Tool.Text, listOf(Dot(55f, 70f)), text = "Revised line")))
        val edit = b.copy(pages = listOf(b.pages.first(), changed))
        index.put(edit)
        assertTrue(index.find("Callig").isEmpty())
        assertEquals(p.id, index.find("Revised")[b.id])
        index.put(edit.copy(title = "Renamed"))
        assertNotNull(index.find("Renamed")[b.id])
        index.put(b.copy(pages = listOf(Page())))
        assertTrue(index.find("Zebra").isEmpty())
    }

    @Test fun retrieval() {
        val q = Book("Notes", List(20) { Page(indexed = "Lesson $it " + if (it == 18)"Velocity" else "Plant") })
        assertTrue(retrieve(q, "Velocity").contains("Page 19"))
    }
}
