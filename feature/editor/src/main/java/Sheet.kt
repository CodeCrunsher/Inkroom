package studio.paper.app

import android.content.Context
import android.graphics.*
import android.os.Build
import android.util.LruCache
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.ink.authoring.*
import androidx.ink.brush.*
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.*
import kotlin.math.*
import kotlinx.coroutines.*

private val paints = object : LruCache<String, Bitmap>(36 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
}
private var handFace: Typeface? = null
private fun brush(t: Tool, col: Int, size: Float) = Brush.createWithColorIntArgb(
    when (t) {
        Tool.Fountain, Tool.Brush -> StockBrushes.pressurePen()
        Tool.Light -> StockBrushes.highlighter()
        Tool.Dash -> StockBrushes.dashedLine()
        else -> StockBrushes.marker()
    },
    col,
    size,
    .1f
)
private val inkCache = LruCache<String, Stroke>(420)
private val nativeAllowed = Build.FINGERPRINT != "robolectric"
private val renderer by lazy { CanvasStrokeRenderer.create() }
private fun stroke(m: Mark): Stroke {
    val key = m.id + ":" + m.updated + ":" + m.color + ":" + m.size
    return inkCache.get(key) ?: run {
        val inputs = MutableStrokeInputBatch()
        m.dots.forEach { d -> inputs.add(InputToolType.STYLUS, d.x, d.y, (d.t - m.first.t).coerceAtLeast(0L), pressure = d.pressure.coerceIn(0f, 1f)) }
        Stroke(brush(m.tool, m.color, m.size), inputs).also { inkCache.put(key, it) }
    }
}
private fun pathOf(pts: List<Dot>): Path = Path().apply {
    val a = pts.first()
    moveTo(a.x, a.y)
    if (pts.size == 1)lineTo(a.x + .05f, a.y)
    for (i in 1..pts.lastIndex)lineTo(pts[i].x, pts[i].y)
}
private fun colorAlpha(c: Int, a: Int) = (c and 0x00ffffff) or (a shl 24)
fun drawMark(c: Canvas, m: Mark, v: Vault, transform: Matrix? = null, load: ((String, () -> Bitmap) -> Bitmap?)? = null) {
    val a = m.first
    val b = m.last
    val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = m.color
        strokeWidth = m.size
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    c.save()
    try {
        if (m.isText || m.tool == Tool.Image)c.rotate(m.angle, a.x, a.y)
        if (m.isText) {
            pen.textSize = m.size
            pen.typeface = when (m.tool) {
                Tool.Heading -> Typeface.DEFAULT_BOLD
                Tool.HandText -> handFace ?: Typeface.createFromAsset(v.context.assets, "hand.ttf").also { handFace = it }
                Tool.Table -> Typeface.MONOSPACE
                else -> Typeface.DEFAULT
            }
            pen.isUnderlineText = m.tool == Tool.Link
            if(m.runs.isNotEmpty()){
                // Fit the glyphs themselves, including ascenders and descenders, not a nominal em square.
                pen.textSize=128f
                val bounds=Rect()
                for(word in m.runs){
                    pen.getTextBounds(word.value,0,word.value.length,bounds)
                    if(bounds.isEmpty)continue
                    c.save()
                    c.translate(a.x+word.x,a.y+word.y)
                    c.scale(word.width/bounds.width(),word.height/bounds.height())
                    c.drawText(word.value,-bounds.left.toFloat(),-bounds.top.toFloat(),pen)
                    c.restore()
                }
                return
            }
            val lines = m.displayLines
            if (m.tool == Tool.Sticky)c.drawRoundRect(a.x - 14, a.y - 10, a.x + lines.maxOf { pen.measureText(it) } + 20, m.box.bottom + 10f, 6f, 6f, Paint().apply { color = 0xffffeda5.toInt() })
            lines.forEachIndexed { i, t -> c.drawText(t, a.x, a.y + m.size * (1 + i * 1.35f), pen) }
            return
        }
        if (m.tool == Tool.Image) {
            val get = { sampleImage(v.asset(m.asset)) }
            val img = if (load == null)get() else load("img" + m.asset, get) ?: return
            val h = distance(a, b) / hypot(1f, img.width.toFloat() / img.height)
            c.drawBitmap(img, null, RectF(a.x, a.y, a.x + h * img.width / img.height, a.y + h), Paint(Paint.FILTER_BITMAP_FLAG))
            return
        }
        if (transform != null && nativeAllowed && m.tool in listOf(Tool.Pen, Tool.Fountain, Tool.Brush, Tool.Fine, Tool.Scribble, Tool.Dash)) {
            if (runCatching { renderer.draw(c, stroke(m), transform) }.isSuccess)return
        }
        pen.style = Paint.Style.STROKE
        when (m.tool) {
            Tool.Light -> {
                pen.alpha = 96
                pen.xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                pen.strokeCap = Paint.Cap.SQUARE
            }
            Tool.Marker -> {
                pen.alpha = 185
                pen.strokeCap = Paint.Cap.SQUARE
            }
            Tool.Dash, Tool.Lasso -> pen.pathEffect = DashPathEffect(floatArrayOf(3 * m.size, 2 * m.size), 0f)
            Tool.Chisel, Tool.Pencil, Tool.Fountain, Tool.Brush -> {
                if (m.dots.size > 1) {
                    m.dots.zipWithNext().forEachIndexed { i, (q, p) ->
                        val width = when (m.tool) {
                            Tool.Chisel -> .19f + abs(sin(atan2(p.y - q.y, p.x - q.x) - .7f))
                            Tool.Pencil -> .32f + p.pressure * .74f + p.tilt * .85f
                            else -> .23f + p.pressure * 1.25f
                        }
                        pen.strokeWidth = width * m.size
                        if (m.tool == Tool.Pencil)pen.alpha = (48 + 110 * p.pressure + i * 37 % 48).toInt().coerceIn(15, 215)
                        c.drawLine(q.x, q.y, p.x, p.y, pen)
                    }
                    return
                }
            }
            else -> Unit
        }
        c.drawPath(pathOf(m.dots), pen)
    } finally {
        c.restore()
    }
}
fun paper(c: Canvas, page: Page) {
    c.drawColor(Color.WHITE)
    val lines = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xffdce2ec.toInt()
        strokeWidth = if (page.paper == "Dots")2.8f else 1.1f
        strokeCap = Paint.Cap.ROUND
    }
    paperLines(page) { x, y, x2, y2 -> c.drawLine(x, y, x2, y2, lines) }
}
fun snapshot(v: Vault, page: Page, w: Int = 1400): Bitmap {
    val h = (w * page.ratio).toInt().coerceIn(1, 4096)
    val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(result)
    c.scale(w / 1000f, w / 1000f)
    paper(c, page)
    if (page.pdf.isNotBlank() || page.image.isNotBlank()) {
        val img = if (page.pdf.isNotBlank())pdfBitmap(v.asset(page.pdf), page.number, w)else sampleImage(v.asset(page.image), w * 2)
        c.drawBitmap(img, null, RectF(0f, 0f, 1000f, page.ratio * 1000), Paint(Paint.FILTER_BITMAP_FLAG))
    }
    page.marks.forEach { drawMark(c, it, v) }
    if (page.rotation == 0)return result
    return Bitmap.createBitmap(result, 0, 0, result.width, result.height, Matrix().apply { postRotate(page.rotation.toFloat()) }, true)
}
data class ToolState(val kind: Tool = Tool.Pen, val color: Int = 0xff232429.toInt(), val width: Float = 3f, val stylus: Boolean = false)
class Sheet(context: Context, val vault: Vault) : FrameLayout(context) {
    var page = Page()
    var tools = ToolState()
    var selected = setOf<String>()
    var hits = listOf<Box>()
    var onWriting: () -> Unit = {}
    var commit: (List<Mark>, Mark?) -> Unit = { _, _ -> }
    var select: (Set<String>) -> Unit = {}
    var tap: (Dot) -> Unit = {}
    var active: () -> Unit = {}
    var error: (String) -> Unit = {}
    var ratio: (Float) -> Unit = {}
    var focusWord: ((Dot) -> Boolean)? = null
    private var scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val busy = mutableSetOf<String>()
    private val bad = mutableSetOf<String>()
    private val main = Matrix()
    private val inverse = Matrix()
    private var zoom = 1f
    private var dx = 0f
    private var dy = 0f
    private var tape = mutableListOf<Dot>()
    private var gesture = Tool.Pen
    private var pointer = -1
    private var moving = false
    private var pinching = false
    private var lastDist = 0f
    private var startX = 0f
    private var startY = 0f
    private var midX = 0f
    private var midY = 0f
    private var hover: Dot? = null
    private var wet: InProgressStrokesView? = null
    private var wetId: InProgressStrokeId? = null
    private var dragX = 0f
    private var dragY = 0f
    private val layer = object : View(context) {
        override fun onDraw(c: Canvas) {
            drawPaper(c)
        }
    }
    init {
        addView(layer, LayoutParams(-1, -1))
        contentDescription = "Page. Draw to write, pinch to zoom, use two fingers to pan."
        isFocusable = true
        if (nativeAllowed) {
            runCatching {
                val view = InProgressStrokesView(context)
                view.addFinishedStrokesListener(object : InProgressStrokesFinishedListener {
                    override fun onStrokesFinished(strokes: Map<InProgressStrokeId, Stroke>) {
                        view.removeFinishedStrokes(strokes.keys)
                    }
                })
                addView(view, LayoutParams(-1, -1))
                wet = view
            }
        }
    }
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope.cancel()
        busy.clear()
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!scope.isActive)scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    }
    fun update(p: Page, t: ToolState, s: Set<String>, h: List<Box>) {
        if (page.id != p.id || page.rotation != p.rotation) {
            reset()
            tape.clear()
            wet?.cancelUnfinishedStrokes()
            wetId = null
            pointer = -1
        }
        page = p
        tools = t
        selected = s
        hits = h
        layer.invalidate()
    }
    fun reset() {
        zoom = 1f
        dx = 0f
        dy = 0f
        layer.invalidate()
    }
    fun changeZoom(f: Float) {
        zoomAt(f, width / 2f, height / 2f)
        layer.invalidate()
    }
    private fun zoomAt(f: Float, x: Float, y: Float) {
        val next = (zoom * f).coerceIn(1f, 6f)
        dx = x - width / 2f + (dx - x + width / 2f) * next / zoom
        dy = y + (dy - y) * next / zoom
        zoom = next
    }
    private fun load(key: String, read: () -> Bitmap): Bitmap? {
        paints.get(key)?.let { return it }
        if (key !in bad && busy.size < 8 && busy.add(key)) {
            scope.launch {
                try {
                    paints.put(key, withContext(Dispatchers.IO) { read() })
                } catch (e: Exception) {
                    if (e !is CancellationException && bad.add(key))error("Could not render this page or image")
                } finally {
                    busy.remove(key)
                    layer.invalidate()
                }
            }
        }
        return null
    }
    private fun drawPaper(c: Canvas) {
        c.drawColor(0xffe9eaed.toInt())
        val p = page
        val h = p.ratio * 1000f
        val sideways = p.rotation % 180 != 0
        val pageWidth = if (sideways)h else 1000f
        val pageHeight = if (sideways)1000f else h
        val unit = width / pageWidth * zoom
        dx = dx.coerceIn(-width * (zoom - 1) / 2, width * (zoom - 1) / 2)
        dy = dy.coerceIn(min(0f, height - pageHeight * unit - 84 * resources.displayMetrics.density), 0f)
        main.reset()
        main.setTranslate(-500f, -h / 2)
        main.postRotate(p.rotation.toFloat())
        main.postScale(unit, unit)
        main.postTranslate(width / 2f + dx, pageHeight * unit / 2 + dy)
        main.invert(inverse)
        c.save()
        c.concat(main)
        c.clipRect(0f, 0f, 1000f, h)
        paper(c, p)
        if (p.image.isNotBlank())load("img" + p.image) { sampleImage(vault.asset(p.image)) }?.let { c.drawBitmap(it, null, RectF(0f, 0f, 1000f, h), null) }
        if (p.pdf.isNotBlank()) {
            val bucket = (ceil(1000 * unit / 256).toInt() * 256).coerceIn(256, 10240)
            val key = p.pdf + "-" + p.number
            if (key + "ratio" !in bad) {
                bad.add(key + "ratio")
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { openRenderer(vault.asset(p.pdf)).use { d -> d.openPage(p.number).use { it.height.toFloat() / it.width } } } }.getOrNull()?.let { if (p.id == page.id && abs(p.ratio - it) > .001f)ratio(it.coerceIn(.15f, 8f)) }
                }
            }
            val area = RectF(0f, 0f, width.toFloat(), height.toFloat())
            inverse.mapRect(area)
            val tile = 512
            val span = tile * 1000f / bucket
            for (x in max(0, (area.left / span).toInt())..min((999 / span).toInt(), (area.right / span).toInt())) {
                for (y in max(0, (area.top / span).toInt())..min((h / span).toInt(), (area.bottom / span).toInt())) {
                    val bmp = load("$key:$bucket:$x:$y") { pdfBitmap(vault.asset(p.pdf), p.number, bucket, x * tile, y * tile, tile) }
                    if (bmp != null)c.drawBitmap(bmp, null, RectF(x * span, y * span, (x + 1) * span, (y + 1) * span), null)
                }
            }
        }
        hits.forEach { c.drawRect(it.left, it.top, it.right, it.bottom, Paint().apply { color = 0x70ffcb25 }) }
        for (m in p.marks) {
            val chosen = m.id in selected
            c.save()
            if (chosen)c.translate(dragX, dragY)
            drawMark(c, m, vault, main, ::load)
            if (chosen) {
                val b = m.box
                c.drawRoundRect(
                    b.left - 6,
                    b.top - 6,
                    b.right + 6,
                    b.bottom + 6,
                    6f,
                    6f,
                    Paint().apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 2f / unit
                        color = 0xff397ce0.toInt()
                    }
                )
            }
            c.restore()
        }
        hover?.let {
            c.drawCircle(
                it.x,
                it.y,
                max(tools.width / 2, 3f / unit),
                Paint().apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.3f / unit
                    color = tools.color
                }
            )
        }
        if (tape.isNotEmpty() && !moving && wetId == null) {
            when (gesture) {
                Tool.Erase, Tool.Rub -> c.drawPath(
                    pathOf(tape),
                    Paint().apply {
                        color = 0x668992a1
                        style = Paint.Style.STROKE
                        strokeWidth = max(16f, tools.width)
                        strokeCap = Paint.Cap.ROUND
                    }
                )
                Tool.Lasso -> drawMark(c, Mark(gesture, tape, 0xff2378e0.toInt(), 2.5f / unit), vault)
                in drawing, in shapes -> drawMark(c, preview(), vault)
                else -> Unit
            }
        }
        c.restore()
    }
    private fun point(x: Float, y: Float): Dot {
        val a = floatArrayOf(x, y)
        inverse.mapPoints(a)
        return Dot(a[0], a[1])
    }
    private fun preview(): Mark = Mark(gesture, if (gesture in shapes)shapeDots(gesture, tape.first(), tape.last())else tape.toList(), tools.color, tools.width)
    override fun onHoverEvent(e: MotionEvent): Boolean {
        hover = if (e.actionMasked == MotionEvent.ACTION_HOVER_EXIT)null else point(e.x, e.y)
        layer.invalidate()
        return true
    }
    private fun clear() {
        tape.clear()
        pointer = -1
        moving = false
        pinching = false
        dragX = 0f
        dragY = 0f
        wetId = null
        layer.invalidate()
    }
    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        val action = e.actionMasked
        val i = e.actionIndex
        val pen = e.getToolType(i) == MotionEvent.TOOL_TYPE_STYLUS || e.getToolType(i) == MotionEvent.TOOL_TYPE_ERASER
        if (action == MotionEvent.ACTION_CANCEL) {
            wet?.cancelUnfinishedStrokes()
            clear()
            return true
        }
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN && pen) {
            active()
            parent.requestDisallowInterceptTouchEvent(true)
            hover = null
            if (pointer >= 0) {
                wet?.cancelUnfinishedStrokes()
                clear()
            }
            pointer = e.getPointerId(i)
            gesture = when {
                e.getToolType(i) == MotionEvent.TOOL_TYPE_ERASER || e.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY) != 0 -> Tool.Erase
                tools.stylus && !pen -> Tool.Hand
                else -> tools.kind
            }
            val p = point(e.getX(i), e.getY(i))
            if (gesture == Tool.Scribble)onWriting()
            moving = gesture == Tool.Lasso && page.marks.any { it.id in selected && it.box.contains(p.x, p.y, 24f) }
            tape.add(p.copy(t = e.eventTime, pressure = e.getPressure(i), tilt = e.getAxisValue(MotionEvent.AXIS_TILT, i)))
            startX = e.getX(i)
            startY = e.getY(i)
            midX = startX
            midY = startY
            if (gesture in listOf(Tool.Pen, Tool.Fountain, Tool.Fine, Tool.Brush, Tool.Scribble, Tool.Dash)) {
                wetId = runCatching { wet?.startStroke(e, pointer, brush(gesture, tools.color, tools.width), inverse) }.getOrNull()
            }
            layer.invalidate()
            return true
        }
        val index = e.findPointerIndex(pointer)
        if (index < 0)return true
        val stylus = e.getToolType(index) == MotionEvent.TOOL_TYPE_STYLUS || e.getToolType(index) == MotionEvent.TOOL_TYPE_ERASER
        if (e.pointerCount > 1 && !stylus) {
            val x = (e.getX(0) + e.getX(1)) / 2
            val y = (e.getY(0) + e.getY(1)) / 2
            val d = hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1))
            if (!pinching) {
                wet?.cancelUnfinishedStrokes()
                wetId = null
                tape.clear()
                pinching = true
            } else if (lastDist > 1) {
                zoomAt(d / lastDist, x, y)
                dx += x - midX
                dy += y - midY
            }
            lastDist = d
            midX = x
            midY = y
            layer.invalidate()
            return true
        }
        if (pinching) {
            if (action == MotionEvent.ACTION_UP)clear()
            return true
        }
        if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP && e.getPointerId(i) != pointer)return true
        if (tape.isEmpty())return true
        val x = e.getX(index)
        val y = e.getY(index)
        if (gesture == Tool.Hand) {
            dx += x - midX
            dy += y - midY
            midX = x
            midY = y
        }
        val p = point(x, y).copy(t = e.eventTime, pressure = e.getPressure(index), tilt = e.getAxisValue(MotionEvent.AXIS_TILT, index))
        if (moving) {
            dragX = p.x - tape.first().x
            dragY = p.y - tape.first().y
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (wetId != null)runCatching { wet?.addToStroke(e, pointer) }
            for (j in 0 until e.historySize) {
                val q = point(e.getHistoricalX(index, j), e.getHistoricalY(index, j)).copy(t = e.getHistoricalEventTime(j), pressure = e.getHistoricalPressure(index, j), tilt = p.tilt)
                if (distance(q, tape.last()) > .3f)tape.add(q)
            }
            if (distance(p, tape.last()) > .25f)tape.add(p)
            if (wetId == null)layer.invalidate()
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            if (wetId != null)runCatching { wet?.finishStroke(e, pointer) }
            if (Build.VERSION.SDK_INT >= 33 && e.flags and MotionEvent.FLAG_CANCELED != 0) {
                clear()
                return true
            }
            if (distance(p, tape.last()) > .25f)tape.add(p)
            val marks = page.marks
            when {
                moving -> commit(marks.map { if (it.id in selected)it.transform(0f, 0f, dragX, dragY)else it }, null)
                gesture == Tool.Erase || gesture == Tool.Rub -> commit(erase(marks, tape, if (tools.kind == gesture)tools.width / 2 else 18f, gesture == Tool.Rub), null)
                gesture == Tool.Lasso -> {
                    val picked = if (tape.size < 4)listOfNotNull(marks.lastOrNull { it.box.contains(p.x, p.y, 12f) })else marks.filter { m -> inPolygon(Dot(m.box.cx, m.box.cy), tape) || m.dots.any { inPolygon(it, tape) } }
                    select(picked.map { it.id }.toSet())
                }
                gesture == Tool.Hand -> {
                    if ((stylus || !tools.stylus || tools.kind == Tool.Hand) && hypot(x - startX, y - startY) < 12 * resources.displayMetrics.density)tap(p)
                }
                gesture == Tool.Text || gesture == Tool.Sticky || gesture == Tool.Check || gesture == Tool.Heading || gesture == Tool.HandText || gesture == Tool.Link || gesture == Tool.Table -> tap(p)
                gesture in drawing || gesture in shapes -> {
                    val m = preview()
                    commit(marks + m, m)
                }
            }
            clear()
        }
        return true
    }
}
