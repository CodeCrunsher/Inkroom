package studio.paper.app

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import studio.paper.core.recognition.DeviceServices
import studio.paper.core.recognition.HandwritingRecognizer
import studio.paper.core.recognition.Writing

private suspend fun <T> Task<T>.resultAsync(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resumeWithException(it) }
    addOnCanceledListener { continuation.cancel() }
}

object Services : DeviceServices, HandwritingRecognizer {
    override val handwriting get() = this
    private val model by lazy { DigitalInkRecognitionModel.builder(DigitalInkRecognitionModelIdentifier.EN_US).build() }
    private val manager get() = RemoteModelManager.getInstance()

    override suspend fun nanoStatus(): String {
        val client = Generation.getClient()
        return try {
            when (client.checkStatus()) {
                FeatureStatus.AVAILABLE -> "Available"
                FeatureStatus.DOWNLOADABLE -> "Supported · download needed"
                FeatureStatus.DOWNLOADING -> "Downloading"
                FeatureStatus.UNAVAILABLE -> "Unavailable for this device or configuration"
                else -> "Unknown status"
            }
        } finally {
            client.close()
        }
    }

    override suspend fun ready() = manager.isModelDownloaded(model).resultAsync()
    override suspend fun download() {
        manager.download(model, DownloadConditions.Builder().requireWifi().build()).resultAsync()
    }

    override suspend fun recognize(strokes: Writing): String {
        val sample = Ink.builder()
        strokes.forEach { line ->
            val path = Ink.Stroke.builder()
            line.forEach { path.addPoint(Ink.Point.create(it.x, it.y, it.timeMs)) }
            sample.addStroke(path.build())
        }
        val client = DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build())
        return try {
            client.recognize(sample.build()).resultAsync().candidates.firstOrNull()?.text.orEmpty()
        } finally {
            client.close()
        }
    }
}
