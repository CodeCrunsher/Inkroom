package studio.paper.app

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.nl.translate.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.documentscanner.*
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

object Extra {
    const val ENABLED = true
    suspend fun scan(a: Activity) = GmsDocumentScanning.getClient(GmsDocumentScannerOptions.Builder().setGalleryImportAllowed(true).setPageLimit(60).setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF).setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL).build()).getStartScanIntent(a).resultAsync()
    fun result(data: Intent) = GmsDocumentScanningResult.fromActivityResultIntent(data)?.pdf?.uri
    suspend fun read(img: Bitmap): String {
        val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            reader.process(InputImage.fromBitmap(img, 0)).resultAsync().text
        } finally {
            reader.close()
        }
    }
    suspend fun translate(text: String, code: String): String {
        val translator = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(TranslateLanguage.ENGLISH).setTargetLanguage(code).build())
        return try {
            translator.downloadModelIfNeeded(DownloadConditions.Builder().requireWifi().build()).resultAsync()
            translator.translate(text).resultAsync()
        } finally {
            translator.close()
        }
    }
    suspend fun nano(text: String): String {
        val client = Generation.getClient()
        return try {
            check(client.checkStatus() == FeatureStatus.AVAILABLE) { "Gemini Nano is unavailable on this device" }
            client.generateContent(text).candidates.first().text
        } finally {
            client.close()
        }
    }
}
