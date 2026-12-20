package studio.paper.app

import studio.paper.core.recognition.DeviceServices

object Services : DeviceServices {
    suspend fun installGestures() = Unit
    suspend fun classify(writing: studio.paper.core.recognition.Writing, isShape: Boolean) = ""
    override val handwriting: studio.paper.core.recognition.HandwritingRecognizer? = null
    override suspend fun nanoStatus() = "Not checked · requires the optional Lab build"
}
