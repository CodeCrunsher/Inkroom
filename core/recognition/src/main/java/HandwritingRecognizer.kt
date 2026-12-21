package studio.paper.core.recognition

data class Point(val x: Float, val y: Float, val timeMs: Long)
typealias Writing = List<List<Point>>

interface HandwritingRecognizer {
    suspend fun ready(): Boolean
    suspend fun download()
    suspend fun recognize(strokes: Writing, preContext: String = ""): String
}

interface DeviceServices {
    val handwriting: HandwritingRecognizer?
    suspend fun nanoStatus(): String
}

// Freeze prompts before collecting handwriting. No answer is provided to the model.
val prompts = listOf("Quick brown fox", "Room 204, 9:15", "007581", "12+7=19", "x^2", "75%", "x<=3", "+/-", "3.14", "O0 I1 l")

data class Trial(val prompt: String, val output: String) {
    val exact get() = prompt == output
    val normalized get() = normalize(prompt) == normalize(output)
}

fun normalize(input: String) = input.filterNot(Char::isWhitespace)
    .replace("≤", "<=").replace("±", "+/-").replace("−", "-").replace("²", "^2")
