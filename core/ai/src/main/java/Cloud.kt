package studio.paper.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

class SafeStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("private_items", Context.MODE_PRIVATE)
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return ks.getKey("local-v1", null) as? SecretKey ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder("local-v1", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }
    fun put(name: String, value: ByteArray) {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        c.updateAAD(name.toByteArray())
        prefs.edit().putString(name, Base64.encodeToString(c.iv + c.doFinal(value), Base64.NO_WRAP)).apply()
    }
    fun get(name: String): ByteArray? {
        val data = Base64.decode(prefs.getString(name, null) ?: return null, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 0, 12))
        c.updateAAD(name.toByteArray())
        return c.doFinal(data, 12, data.size - 12)
    }
    fun remove(name: String) = prefs.edit().remove(name).apply()
    fun names() = prefs.all.keys.filter { it.startsWith("signature-") }.sorted()
}
data class Provider(val name: String, val model: String, val endpoint: String = "") {
    val url: String get() = when (name) {
        "Gemini" -> "https://generativelanguage.googleapis.com/v1beta/models/$model:streamGenerateContent?alt=sse"
        "Claude" -> "https://api.anthropic.com/v1/messages"
        else -> endpoint.trimEnd('/') + "/chat/completions"
    }
    val alias get() = "key:$name:" + if (name == "Compatible")endpoint else ""
}
interface AiProvider {
    suspend fun ask(prompt: String, picture: String?, onText: (String) -> Unit): String
}
class Cloud(private val target: Provider, private val safe: SafeStore, private val mime: String = "image/png") : AiProvider {
    @Volatile private var active: HttpsURLConnection? = null
    fun cancel() {
        active?.disconnect()
    }
    override suspend fun ask(prompt: String, picture: String?, onText: (String) -> Unit): String = withContext(Dispatchers.IO) {
        val key = safe.get(target.alias)?.decodeToString() ?: error("Save a key for this provider first")
        require(target.model.matches(Regex("[A-Za-z0-9_./:-]{1,150}")))
        val url = URL(target.url)
        require(url.protocol == "https" && url.userInfo == null && url.host.isNotBlank())
        fun obj(vararg entries: Pair<String, Any>) = JSONObject(mapOf(*entries))
        val gem = target.name == "Gemini"
        val claude = target.name == "Claude"
        val parts = JSONArray()
        if (picture != null) {
            parts.put(
                when {
                    gem -> obj("inline_data" to obj("mime_type" to mime, "data" to picture))
                    claude -> obj("type" to "image", "source" to obj("type" to "base64", "media_type" to "image/png", "data" to picture))
                    else -> obj("type" to "image_url", "image_url" to obj("url" to "data:image/png;base64,$picture"))
                }
            )
        }
        parts.put(if (gem)obj("text" to prompt)else obj("type" to "text", "text" to prompt))
        val body = if (gem)obj("contents" to JSONArray().put(obj("parts" to parts)))else obj("model" to target.model, "max_tokens" to 3000, "stream" to true, "messages" to JSONArray().put(obj("role" to "user", "content" to parts)))
        for (attempt in 0..2) {
            ensureActive()
            val req = url.openConnection() as HttpsURLConnection
            active = req
            try {
                req.requestMethod = "POST"
                req.instanceFollowRedirects = false
                req.connectTimeout = 15000
                req.readTimeout = 45000
                req.doOutput = true
                req.setRequestProperty("Content-Type", "application/json")
                when {
                    gem -> req.setRequestProperty("x-goog-api-key", key)
                    claude -> {
                        req.setRequestProperty("x-api-key", key)
                        req.setRequestProperty("anthropic-version", "2023-06-01")
                    }
                    else -> req.setRequestProperty("Authorization", "Bearer $key")
                }
                req.outputStream.use { it.write(body.toString().toByteArray()) }
                val status = req.responseCode
                if (status in listOf(429, 502, 503, 504) && attempt < 2) {
                    delay(600L shl attempt)
                    continue
                }
                check(status in 200..299) { "Provider returned HTTP $status. Check key, model and quota." }
                val result = StringBuilder()
                req.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        ensureActive()
                        if (line.startsWith("data:") && !line.contains("[DONE]")) {
                            val data = JSONObject(line.removePrefix("data:").trim())
                            val part = when {
                                gem -> data.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text")
                                claude -> data.optJSONObject("delta")?.optString("text")
                                else -> data.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta")?.optString("content")
                            }
                            if (!part.isNullOrEmpty()) {
                                result.append(part)
                                onText(result.toString())
                            }
                        }
                    }
                }
                check(result.isNotEmpty()) { "No response. Check that this model supports streaming." }
                return@withContext result.toString()
            } finally {
                req.disconnect()
                active = null
            }
        }
        error("Provider busy. Try later.")
    }
}
