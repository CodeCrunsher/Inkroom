package studio.paper.app

import kotlin.math.*
import kotlin.random.Random

// A single, editable sketchbook leaf. All paths and lettering are ordinary note objects.
fun firstNote(): Book {
    val marks = mutableListOf<Mark>()
    val green = 0xff28765c.toInt()
    val deep = 0xff1d4f40.toInt()
    val ink = 0xff232529.toInt()
    val ochre = 0xffd68a11.toInt()
    val gold = 0xfffac842.toInt()
    val rnd = Random(25)
    fun words(x: Int, y: Int, s: String, size: Int, col: Int = ink, tilt: Float = 0f) {
        marks += Mark(Tool.HandText, listOf(Dot(x.toFloat(), y.toFloat())), col, size.toFloat(), s, angle = tilt)
    }
    fun curve(col: Int, w: Float, pts: List<Dot>) {
        marks += Mark(Tool.Line, pts, col, w)
    }
    fun line(col: Int, w: Float, vararg xy: Int) {
        curve(col, w, xy.asList().chunked(2).map { Dot(it[0].toFloat(), it[1].toFloat()) })
    }
    fun leaf(x: Float, y: Float, angle: Float, length: Float, width: Float, c: Int) {
        fun pt(k: Float, f: Float) = Dot(x + k * length * cos(angle) - f * sin(angle), y + k * length * sin(angle) + f * cos(angle))
        for (j in -11..11) {
            curve(
                c,
                5.6f,
                List(31) {
                    val t = it / 30f
                    pt(t, (width * j / 11 + 12) * sin(t * PI.toFloat()) + rnd.nextFloat() * 2)
                }
            )
        }
        curve(
            if (c == green)deep else green,
            2.6f,
            List(33) {
                val t = it / 32f
                pt(t, 12 * sin(t * PI.toFloat()))
            }
        )
        for (j in 1..7) {
            for (side in listOf(-1, 1)) {
                val t = j * .097f
                val f = sin(t * PI.toFloat())
                curve(0xff9bb57a.toInt(), 1.8f, listOf(pt(t, 12 * f), pt(t + .16f, 12 * f + side * width * f * .84f)))
            }
        }
    }
    words(74, 36, "Citrus limon", 85, deep, -2f)
    words(683, 78, "Botanical studies   /   01", 27, green)
    line(gold, 6f, 81, 145, 172, 141, 305, 138, 426, 141)
    words(76, 173, "What makes a lemon so fragrant?", 43, ink)
    line(deep, 9f, 309, 457, 379, 415, 443, 382, 538, 368, 643, 316, 704, 271)
    leaf(442f, 381f, -2.83f, 192f, 48f, deep)
    leaf(534f, 365f, -1.69f, 125f, 33f, green)
    leaf(609f, 337f, -.03f, 191f, 47f, deep)
    leaf(396f, 408f, 2.88f, 183f, 43f, green)
    line(deep, 10f, 458, 382, 469, 416, 476, 448)
    fun lemon(t: Float, f: Float): Dot {
        val d = sin(t * PI.toFloat()).coerceAtLeast(0f)
        val breadth = (d.pow(.48f) * 133 + 6 - 12 * exp(-((t - .93f) * 20).pow(2)))
        return Dot(461 + 130 * t + f * breadth * .89f, 424 + 297 * t - f * breadth * .44f)
    }
    for (j in -36..36) {
        curve(
            if (j < -25) {
                0xffedaa1e.toInt()
            } else if (j < 12) {
                gold
            } else {
                0xffffd952.toInt()
            },
            5.8f,
            List(68) { i ->
                val q = lemon(i / 67f, j / 36f)
                q.copy(x = q.x + rnd.nextFloat() * 2)
            }
        )
    }
    for (j in 0..90) {
        val a = lemon(.12f + rnd.nextFloat() * .74f, rnd.nextFloat() * .61f - .93f)
        curve(ochre, 2.5f, listOf(a, a.copy(x = a.x + 1.3f)))
    }
    curve(0xffffef99.toInt(), 9f, List(18) { lemon(.17f + it * .012f, .63f) })
    words(85, 528, "Oil glands", 39, green, -4f)
    words(84, 578, "in the peel", 33)
    line(ink, 2f, 251, 566, 313, 555, 361, 562, 397, 578)
    line(ink, 2f, 379, 560, 397, 578, 371, 580)
    words(741, 470, "Glossy leaf", 36, green, 2f)
    line(ink, 2f, 806, 455, 792, 417, 756, 391)
    line(ink, 2f, 776, 391, 756, 391, 763, 410)
    words(83, 785, "The zest holds tiny pockets of aromatic oil.", 40)
    line(gold, 4f, 181, 838, 251, 835, 309, 839)
    words(83, 854, "Try rubbing a strip of peel between your fingers.", 37, green)
    words(83, 1006, "Next sketch", 45, ink)
    words(85, 1081, "○   Compare a lime and a grapefruit", 36)
    words(85, 1140, "○   Look at a cross section under a lens", 36)
    return Book("Lemon study", listOf(Page(marks = marks)), folder = "Sketchbook", tags = "botany", pinned = true)
}
fun starterPages(): List<Book> {
    val gray = 0xff696a70.toInt()
    val blue = 0xff294eaa.toInt()
    val forest = 0xff216448.toInt()
    val yellow = 0xffffc94a.toInt()
    fun title(s: String) = Mark(Tool.Heading, listOf(Dot(69f, 72f)), size = 52f, text = s)
    fun text(s: String, y: Int, color: Int = gray, x: Int = 72, size: Float = 28f) = Mark(Tool.Text, listOf(Dot(x.toFloat(), y.toFloat())), color, size, s)
    fun line(y: Int, color: Int = 0xffd7d8dd.toInt()) = Mark(Tool.Line, listOf(Dot(72f, y.toFloat()), Dot(927f, y.toFloat())), color, 2f)
    val week = buildList {
        add(title("Week of"))
        add(Mark(Tool.Line, listOf(Dot(316f, 127f), Dot(740f, 127f)), blue, 3f))
        listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday").forEachIndexed { i, day ->
            add(line(186 + i * 166))
            add(text(day, 200 + i * 166, if (i > 4)forest else blue))
        }
    }
    val meeting = buildList {
        add(title("Meeting notes"))
        add(text("Date", 92, gray, 670))
        for ((name, y) in listOf("Agenda" to 194, "Decisions" to 580, "Follow-up" to 954)) {
            add(text(name, y, forest))
            add(line(y + 49))
        }
        repeat(3) { i ->
            add(Mark(Tool.Check, listOf(Dot(75f, 1048f + i * 85)), size = 32f, text = "☐  "))
            add(line(1096 + i * 85))
        }
    }
    val guide = buildList {
        add(title("Writing in Inkroom"))
        listOf(
            "Pen tray" to "Tap a pen to write. Tap it again for width, color and more tips.",
            "Handwriting" to "In Lab, tap the squiggle and download English on Wi-Fi.\nWrite, then pause. Undo brings your pen strokes back.",
            "Move and edit" to "Loop the lasso around ink or text, then drag your selection.\nTap a color to change it. Pan lets you tap text to edit.",
            "Navigate" to "Use two fingers to zoom or move the page. The corners\nicon hides the toolbar. Tap the title to rename a note.",
            "Keep a copy" to "Export an editable note or back up the library in Settings.\nThe two editions have separate libraries."
        ).forEachIndexed { i, (name, body) ->
            val y = 195 + i * 217
            add(Mark(Tool.Light, listOf(Dot(73f, y + 31f), Dot(74f + name.length * 16f, y + 31f)), yellow, 23f))
            add(text(name, y, blue, size = 32f))
            add(text(body, y + 64, size = 26f))
        }
    }
    return listOf(
        firstNote(),
        Book("Writing in Inkroom", listOf(Page(marks = guide)), folder = "Notes"),
        Book("Weekly planner", listOf(Page(marks = week)), folder = "Templates"),
        Book("Meeting notes", listOf(Page(marks = meeting)), folder = "Templates")
    )
        .mapIndexed { i, b -> b.copy(modified = now() - i * 1000) }
}
