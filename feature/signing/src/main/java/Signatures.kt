package studio.paper.app

import java.io.*
import org.json.JSONArray

fun SafeStore.saveSignature(list: List<Mark>) {
    require(list.isNotEmpty())
    val data = ByteArrayOutputStream()
    DataOutputStream(data).use {
        val meta = JSONArray(list.map { m -> m.meta() }).toString().toByteArray()
        it.writeInt(meta.size)
        it.write(meta)
        it.write(encodeMarks(list))
    }
    put("signature-" + now(), data.toByteArray())
}
fun SafeStore.signature(name: String): List<Mark> {
    val bytes = get(name) ?: error("Signature unavailable")
    val data = DataInputStream(bytes.inputStream())
    val json = ByteArray(data.readInt())
    data.readFully(json)
    return decodeMarks(JSONArray(String(json)), data.readBytes())
}
fun fittedSignature(marks: List<Mark>, at: Dot, width: Float = 260f): List<Mark> {
    val x = marks.minOf { it.box.left }
    val y = marks.minOf { it.box.top }
    val k = width / (marks.maxOf { it.box.right } - x).coerceAtLeast(28f)
    return marks.map { it.transform(x, y, at.x - x, at.y - y, scale = k).copy(id = uid(), time = now()) }
}
