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
import com.google.mlkit.vision.digitalink.recognition.RecognitionContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import studio.paper.core.recognition.DeviceServices
import studio.paper.core.recognition.HandwritingRecognizer
import studio.paper.core.recognition.Writing

internal suspend fun <T> Task<T>.resultAsync(): T = suspendCancellableCoroutine { continuation ->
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

    private val shape by lazy { DigitalInkRecognitionModel.builder(DigitalInkRecognitionModelIdentifier.SHAPES).build() }
    private val gesture by lazy { DigitalInkRecognitionModel.builder(DigitalInkRecognitionModelIdentifier.EN_US_GESTURE).build() }
    suspend fun installGestures() {
        for (item in listOf(shape, gesture)) manager.download(item, DownloadConditions.Builder().requireWifi().build()).resultAsync()
    }
    suspend fun classify(writing: Writing, isShape: Boolean) = process(writing, if (isShape)shape else gesture)

    // App-lifetime text client. Cancellation of one request must never close the next one.
    private val writer by lazy { DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build()) }
    override suspend fun recognize(strokes: Writing, preContext: String): String = process(strokes, model, preContext)
    private suspend fun process(strokes: Writing, engine: DigitalInkRecognitionModel, preContext: String = ""): String {
        val sample = Ink.builder()
        strokes.forEach { line ->
            val path = Ink.Stroke.builder()
            line.forEach { path.addPoint(Ink.Point.create(it.x, it.y, it.timeMs)) }
            sample.addStroke(path.build())
        }
        val client = if (engine === model)writer else DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(engine).build())
        return try {
            val result = if (engine === model)client.recognize(sample.build(), RecognitionContext.builder().setPreContext(preContext.takeLast(128)).build())else client.recognize(sample.build())
            result.resultAsync().candidates.firstOrNull()?.text.orEmpty()
        } finally {
            if (engine !== model)client.close()
        }
    }
}
