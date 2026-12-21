package studio.paper.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.*
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.form.*
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.*
import kotlin.math.*

fun sampleImage(file: File, max: Int = 1800): Bitmap {
    val opts = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        inSampleSize = 1
    }
    BitmapFactory.decodeFile(file.path, opts)
    require(opts.outWidth > 0 && opts.outHeight > 0)
    while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > max)opts.inSampleSize *= 2
    opts.inJustDecodeBounds = false
    return requireNotNull(BitmapFactory.decodeFile(file.path, opts))
}
fun openRenderer(f: File): PdfRenderer {
    val fd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    try {
        return PdfRenderer(fd)
    } catch (e: Throwable) {
        fd.close()
        throw e
    }
}
fun pdfPages(v: Vault, hash: String): List<Page> {
    val f = v.asset(hash)
    require(f.length() in 5..268435456)
    require(f.inputStream().use { it.readBytesHeader() }.contains("%PDF-")) { "Invalid PDF header" }
    return openRenderer(f).use { doc ->
        require(doc.pageCount in 1..5000) { "Choose a PDF with 1–5,000 pages" }
        val first = doc.openPage(0).use { it.height.toFloat() / it.width }
        List(doc.pageCount) { Page(pdf = hash, number = it, ratio = first.coerceIn(.15f, 8f)) }
    }
}
private fun InputStream.readBytesHeader(): String {
    val data = ByteArray(1024)
    read(data)
    return String(data, Charsets.ISO_8859_1)
}
fun pdfBitmap(file: File, n: Int, width: Int, x: Int = 0, y: Int = 0, side: Int = 0): Bitmap = openRenderer(file).use { doc ->
    doc.openPage(n).use { p ->
        val scale = width.toFloat() / p.width
        val bitmap = Bitmap.createBitmap(if (side > 0)side else width, if (side > 0)side else (p.height * scale).roundToInt().coerceIn(1, 4096), Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(-1)
        val m = Matrix().apply {
            setScale(scale, scale)
            postTranslate(-x.toFloat(), -y.toFloat())
        }
        p.render(bitmap, null, m, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        bitmap
    }
}
data class Word(val text: String, val box: Box)
data class Field(val key: String, val value: String, val options: List<String>)
data class SourceInfo(val body: String, val words: List<Word>, val fields: List<Field>, val outline: List<Pair<String, Int>>, val links: List<Word>)
private fun memory(v: Vault) = MemoryUsageSetting.setupMixed(16L * 1024 * 1024).setTempDir(v.context.cacheDir)
private fun doc(v: Vault, hash: String) = PDDocument.load(v.asset(hash), memory(v))
fun inspect(v: Vault, page: Page): SourceInfo = doc(v, page.pdf).use { d ->
    val pg = d.getPage(page.number)
    val rect = pg.cropBox
    val u = 1000f / (if (pg.rotation % 180 == 0)rect.width else rect.height)
    val words = mutableListOf<Word>()
    val stripper = object : PDFTextStripper() {
        override fun writeString(s: String, positions: MutableList<TextPosition>) {
            super.writeString(s, positions)
            val buffer = mutableListOf<TextPosition>()
            fun flush() {
                if (buffer.isEmpty())return
                val q = buffer.first()
                val last = buffer.last()
                words += Word(buffer.joinToString("") { it.unicode }, Box(q.x * u, (q.y - q.height * 1.2f) * u, (last.x + last.width) * u, (q.y + q.height * .2f) * u))
                buffer.clear()
            }
            for (p in positions) {
                if (p.unicode.isBlank())flush() else buffer.add(p)
            }
            flush()
        }
    }.apply {
        startPage = page.number + 1
        endPage = startPage
        sortByPosition = true
    }
    val body = stripper.getText(d).take(150000)
    val fields = d.documentCatalog.acroForm?.fieldTree?.mapNotNull { f ->
        when (f) {
            is PDCheckBox -> Field(f.fullyQualifiedName, if (f.isChecked)f.onValue else "Off", listOf("Off", f.onValue))
            is PDRadioButton -> Field(f.fullyQualifiedName, f.valueAsString, f.exportValues.ifEmpty { f.onValues.toList() })
            is PDChoice -> Field(f.fullyQualifiedName, f.value.firstOrNull().orEmpty(), f.options)
            is PDTextField -> if (f.isPassword)null else Field(f.fullyQualifiedName, f.valueAsString, emptyList())
            else -> null
        }
    }.orEmpty()
    val outline = mutableListOf<Pair<String, Int>>()
    var item = d.documentCatalog.documentOutline?.firstChild
    while (item != null && outline.size < 500) {
        val entry = item
        val pos = entry.findDestinationPage(d)?.let { d.pages.indexOf(it) } ?: -1
        outline.add(entry.title.orEmpty() to pos)
        item = entry.nextSibling
    }
    val links = pg.annotations.filterIsInstance<PDAnnotationLink>().mapNotNull { link ->
        val dest = link.destination as? PDPageDestination
        val url = (link.action as? PDActionURI)?.uri ?: dest?.let { "#" + it.retrievePageNumber() } ?: return@mapNotNull null
        val a = link.rectangle ?: return@mapNotNull null
        Word(url, Box((a.lowerLeftX - rect.lowerLeftX) * u, (rect.upperRightY - a.upperRightY) * u, (a.upperRightX - rect.lowerLeftX) * u, (rect.upperRightY - a.lowerLeftY) * u))
    }
    SourceInfo(body, words, fields, outline, links)
}
fun fill(v: Vault, hash: String, key: String, value: String): String = doc(v, hash).use { d ->
    val form = requireNotNull(d.documentCatalog.acroForm)
    require(d.currentAccessPermission.canFillInForm())
    form.getField(key).setValue(value)
    val file = File.createTempFile("form", ".pdf", v.context.cacheDir)
    try {
        d.save(file)
        file.inputStream().use { v.ingest(it) }
    } finally {
        file.delete()
    }
}
private fun drawPdfMark(v: Vault, d: PDDocument, c: PDPageContentStream, m: Mark) {
    val a = m.first
    val b = m.last
    val s = m.size
    val r = m.color shr 16 and 255
    val g = m.color shr 8 and 255
    val blue = m.color and 255
    c.saveGraphicsState()
    c.setStrokingColor(r, g, blue)
    c.setNonStrokingColor(r, g, blue)
    c.setLineWidth(s)
    c.setLineCapStyle(1)
    c.setLineJoinStyle(1)
    if (m.tool == Tool.Light || m.tool == Tool.Marker) {
        val alpha = if (m.tool == Tool.Light).38f else .76f
        c.setGraphicsStateParameters(
            PDExtendedGraphicsState().apply {
                strokingAlphaConstant = alpha
                nonStrokingAlphaConstant = alpha
            }
        )
    }
    if (m.tool == Tool.Dash)c.setLineDashPattern(floatArrayOf(3 * s, 2 * s), 0f)
    if (m.isText || m.tool == Tool.Image) {
        c.transform(com.tom_roush.pdfbox.util.Matrix.getTranslateInstance(a.x, a.y))
        c.transform(com.tom_roush.pdfbox.util.Matrix.getRotateInstance(m.angle * PI / 180, 0f, 0f))
    }
    when {
        m.tool == Tool.Image -> {
            val bitmap = sampleImage(v.asset(m.asset))
            val img = LosslessFactory.createFromImage(d, bitmap)
            val height = hypot(b.x - a.x, b.y - a.y) / hypot(1f, bitmap.width.toFloat() / bitmap.height)
            c.drawImage(img, 0f, height, height * bitmap.width / bitmap.height, -height)
        }
        m.isText -> {
            if (m.tool == Tool.Sticky) {
                c.setNonStrokingColor(255, 238, 154)
                c.addRect(-10f, -8f, m.box.right - a.x + 30, m.box.bottom - a.y + 16)
                c.fill()
                c.setNonStrokingColor(r, g, blue)
            }
            val font = if (m.tool == Tool.Heading)PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA
            if (m.runs.isNotEmpty()) {
                for (word in m.runs) {
                    val advance = runCatching { font.getStringWidth(word.value) }.getOrNull()
                    if (advance != null && advance > 0f) {
                        val glyphs = runCatching {
                            font.encode(word.value).map { code ->
                                android.graphics.RectF().also { font.getPath(font.codeToName(code.toInt() and 255)).computeBounds(it, true) }
                            }
                        }.getOrNull().orEmpty()
                        val unit = font.fontMatrix.scaleY * 1000f
                        val top = (glyphs.maxOfOrNull { it.bottom }?.times(unit) ?: 0f).takeIf { it > 0f } ?: 718f
                        val bottom = glyphs.minOfOrNull { it.top }?.times(unit) ?: 0f
                        val height = word.height / (top - bottom).coerceAtLeast(1f)
                        c.beginText()
                        c.setFont(font, 1000f)
                        c.setTextMatrix(com.tom_roush.pdfbox.util.Matrix(word.width / advance, 0f, 0f, -height, word.x, word.y + height * top))
                        c.showText(word.value)
                        c.endText()
                    } else {
                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            textSize = 100f
                            color = m.color
                        }
                        val rect = android.graphics.Rect()
                        paint.getTextBounds(word.value, 0, word.value.length, rect)
                        val bitmap = Bitmap.createBitmap(rect.width().coerceIn(1, 4096), rect.height().coerceIn(1, 512), Bitmap.Config.ARGB_8888)
                        android.graphics.Canvas(bitmap).drawText(word.value, -rect.left.toFloat(), -rect.top.toFloat(), paint)
                        c.drawImage(LosslessFactory.createFromImage(d, bitmap), word.x, word.baseline, word.width, -word.height)
                        bitmap.recycle()
                    }
                }
                c.restoreGraphicsState()
                return
            }
            m.displayLines.forEachIndexed { i, line ->
                if (line.isNotEmpty() && (m.tool == Tool.HandText || runCatching { font.encode(line) }.isFailure)) {
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = 2f * s
                        color = m.color
                        if (m.tool == Tool.HandText)typeface = android.graphics.Typeface.createFromAsset(v.context.assets, "hand.ttf")
                    }
                    val w = ceil(paint.measureText(line) + s).toInt().coerceIn(1, 4096)
                    val h = ceil(s * 3.1f).toInt().coerceIn(1, 1000)
                    val raster = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    android.graphics.Canvas(raster).drawText(line, s * .25f, s * 2.3f, paint)
                    c.drawImage(LosslessFactory.createFromImage(d, raster), -s * .125f, s * (i * 1.35f - .15f) + h / 2f, w / 2f, -h / 2f)
                    raster.recycle()
                    return@forEachIndexed
                }
                c.beginText()
                c.setFont(font, s)
                c.setTextMatrix(com.tom_roush.pdfbox.util.Matrix(1f, 0f, 0f, -1f, 0f, s * (1 + i * 1.35f)))
                val plain = line.map { ch -> if (runCatching { font.encode(ch.toString()) }.isSuccess)ch else '?' }.joinToString("")
                c.showText(plain)
                c.endText()
            }
        }
        else -> {
            c.moveTo(a.x, a.y)
            if (m.dots.size == 1)c.lineTo(a.x + .1f, a.y)
            for (i in 1 until m.dots.size)c.lineTo(m.dots[i].x, m.dots[i].y)
            c.stroke()
        }
    }
    c.restoreGraphicsState()
}
fun paperLines(page: Page, draw: (Float, Float, Float, Float) -> Unit) {
    val h = page.ratio * 1000
    val gap = when (page.paper) {
        "Wide" -> 60
        "Grid" -> 36
        "Graph" -> 22
        "Music" -> 14
        else -> 44
    }
    when (page.paper) {
        "Blank" -> return
        "Music" -> for (y in 110..h.toInt() step 168) {
            repeat(5) {
                val t = y + it * 14f
                draw(45f, t, 955f, t)
            }
        }
        "Dots" -> for (y in 32..h.toInt() step 32)for (x in 32..985 step 32)draw(x.toFloat(), y.toFloat(), x + .5f, y.toFloat())
        else -> {
            for (y in gap..h.toInt() step gap)draw(0f, y.toFloat(), 1000f, y.toFloat())
            if (page.paper == "Grid" || page.paper == "Graph")for (x in gap..1000 step gap)draw(x.toFloat(), 0f, x.toFloat(), h)
            if (page.paper == "Cornell") {
                draw(245f, 0f, 245f, h - 195)
                draw(0f, h - 195, 1000f, h - 195)
            }
        }
    }
}
fun exportPdf(v: Vault, pages: List<Page>, out: OutputStream) {
    val sources = mutableMapOf<String, PDDocument>()
    try {
        PDDocument(memory(v)).use { d ->
            for (p in pages) {
                val pg = if (p.pdf.isBlank()) {
                    PDPage(PDRectangle(612f, 612f * p.ratio)).also { d.addPage(it) }
                } else {
                    val source = sources.getOrPut(p.pdf) {
                        doc(v, p.pdf).also { src ->
                            require(src.currentAccessPermission.canModify()) { "PDF does not allow editing" }
                            src.documentCatalog.acroForm?.let { if (it.fields.isNotEmpty())it.flatten() }
                        }
                    }
                    val orig = source.getPage(p.number)
                    d.importPage(orig).also { it.resources = orig.resources }
                }
                val box = pg.cropBox
                val u = (if (pg.rotation % 180 == 0)box.width else box.height) / 1000f
                PDPageContentStream(d, pg, PDPageContentStream.AppendMode.APPEND, true, true).use { c ->
                    val matrix = when (pg.rotation) {
                        90 -> floatArrayOf(0f, u, u, 0f, box.lowerLeftX, box.lowerLeftY)
                        180 -> floatArrayOf(-u, 0f, 0f, u, box.upperRightX, box.lowerLeftY)
                        270 -> floatArrayOf(0f, -u, -u, 0f, box.upperRightX, box.upperRightY)
                        else -> floatArrayOf(u, 0f, 0f, -u, box.lowerLeftX, box.upperRightY)
                    }
                    c.transform(com.tom_roush.pdfbox.util.Matrix(matrix[0], matrix[1], matrix[2], matrix[3], matrix[4], matrix[5]))
                    if (p.image.isNotEmpty())c.drawImage(LosslessFactory.createFromImage(d, sampleImage(v.asset(p.image))), 0f, 1000 * p.ratio, 1000f, -1000 * p.ratio)
                    c.setLineWidth(if (p.paper == "Dots")2.2f else .85f)
                    c.setLineCapStyle(1)
                    c.setStrokingColor(213, 221, 233)
                    paperLines(p) { x, y, xx, yy ->
                        c.moveTo(x, y)
                        c.lineTo(xx, yy)
                        c.stroke()
                    }
                    p.marks.forEach { drawPdfMark(v, d, c, it) }
                }
                pg.rotation = (pg.rotation + p.rotation) % 360
            }
            d.save(out)
        }
    } finally {
        sources.values.forEach { it.close() }
    }
}
fun pdfSearchPages(v: Vault, hash: String): Map<Int, String> = doc(v, hash).use { source ->
    if (!source.currentAccessPermission.canExtractContent())return@use emptyMap()
    val result = mutableMapOf<Int, String>()
    var remaining = 8000000
    val reader = object : PDFTextStripper() {
        private var buffer = StringBuilder()
        override fun startPage(page: PDPage) {
            super.startPage(page)
            buffer = StringBuilder()
        }
        override fun writeString(text: String, positions: MutableList<TextPosition>) {
            val limit = minOf(remaining, 70000 - buffer.length)
            if (limit > 0) {
                val part = text.take(limit)
                buffer.append(part).append(" ")
                remaining -= part.length
            }
        }
        override fun endPage(page: PDPage) {
            super.endPage(page)
            if (buffer.isNotBlank())result[currentPageNo - 1] = buffer.toString()
        }
    }
    reader.writeText(
        source,
        object : Writer() {
            override fun write(cbuf: CharArray, off: Int, len: Int) = Unit
            override fun flush() = Unit
            override fun close() = Unit
        }
    )
    result
}
