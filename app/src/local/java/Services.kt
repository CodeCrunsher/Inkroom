package studio.paper.app

import studio.paper.core.recognition.DeviceServices

object Services : DeviceServices {
    override val handwriting = null
    override suspend fun nanoStatus() = "Not checked · requires the optional Lab build"
}
