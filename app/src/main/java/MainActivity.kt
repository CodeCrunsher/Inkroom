package studio.paper.app

import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.*
import android.provider.OpenableColumns
import android.view.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.lifecycleScope
import java.io.File
import kotlinx.coroutines.*
import studio.paper.core.ui.PaperTheme
import studio.paper.feature.settings.DeviceSettings
import studio.paper.feature.settings.Metrics

class MainActivity : ComponentActivity() {
    val w by viewModels<Workspace>()
    private val metrics = Metrics()
    private var quick = false
    private var locked by mutableStateOf(false)
    private var pendingFile: (() -> Unit)? = null
    private var dismissed = false
    private var player: MediaPlayer? = null
    private var inputKind = ""
    private var outputKind = ""
    private val open = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null)receive(uri, inputKind) }
    private val create = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> r.data?.data?.let { if (r.resultCode == RESULT_OK)afterUnlock { w.export(it, outputKind) } } }
    private val scan = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r -> r.data?.let { data -> Extra.result(data)?.let { receive(it, "PDF") } } }
    private val tree = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                w.prefs.edit().putString("sync", uri.toString()).apply()
                w.mode = "Settings"
            }.onFailure { w.notify("Cannot use this folder") }
        }
    }
    fun chooseFolder() {
        w.mode = ""
        tree.launch(null)
    }
    private val mic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { if (it)record()else w.notify("Microphone permission is needed to record") }
    private fun afterUnlock(action: () -> Unit) {
        if (locked) pendingFile = action else action()
    }

    fun receive(uri: Uri, kind: String) {
        if (uri.scheme != "content") return
        if (locked) {
            pendingFile = { receive(uri, kind) }
            return
        }
        lifecycleScope.launch {
            val name = withContext(Dispatchers.IO) { runCatching { contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst())it.getString(0)else null } }.getOrNull() }
            w.importFile(uri, kind, name ?: "Imported document")
        }
    }
    fun chooseFile(kind: String) {
        inputKind = kind
        w.mode = ""
        open.launch(
            when (kind) {
                "Restore" -> arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")
                "Image", "Background", "Photo signature" -> arrayOf("image/*")
                else -> arrayOf("application/pdf")
            }
        )
    }
    fun saveFile(kind: String) {
        outputKind = kind
        w.mode = ""
        val ext = when (kind) {
            "Backup", "Bundle" -> "zip"
            "PNG" -> "png"
            else -> "pdf"
        }
        val name = if (kind == "Backup")"Inkroom backup" else w.book?.title?.replace("/", "-") ?: "Note"
        create.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).setType(if (ext == "png")"image/png" else "application/$ext").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "$name · copy.$ext"))
    }
    fun startScan() {
        w.job("Opening scanner") {
            scan.launch(IntentSenderRequest.Builder(Extra.scan(this)).build())
            w.mode = ""
        }
    }
    fun record() {
        val service = Intent(this, AudioCapture::class.java)
        if (AudioCapture.owner != "") {
            stopService(service)
            return
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            mic.launch(android.Manifest.permission.RECORD_AUDIO)
            return
        }
        service.putExtra("note", w.book?.id ?: return)
        if (Build.VERSION.SDK_INT >= 26)startForegroundService(service)else startService(service)
    }
    fun play(hash: String, ms: Long = 0) {
        player?.release()
        player = MediaPlayer().apply {
            setDataSource(w.v.asset(hash).path)
            setOnPreparedListener {
                it.seekTo(ms.coerceIn(0L, it.duration.toLong()).toInt())
                it.start()
            }
            prepareAsync()
        }
    }
    fun stopAudio() {
        player?.release()
        player = null
    }
    fun visit(value: String) {
        if (value.startsWith("#")) {
            value.drop(1).toIntOrNull()?.let { w.go(it - 1) }
        } else if (value.startsWith("note:")) {
            w.books.find { it.title.equals(value.drop(5), true) && !it.trash }?.let { w.open(it) }
        } else if (value.startsWith("https://") || value.startsWith("http://")) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(value))) }.onFailure { w.notify("No browser available") }
        } else {
            w.notify("Use https://, #page or note:Title")
        }
    }
    fun authenticate(enable: Boolean = false) {
        val km = getSystemService(KeyguardManager::class.java)
        if (!km.isDeviceSecure) {
            w.notify("Set up a screen lock first")
            return
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val bm = android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG or android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
            android.hardware.biometrics.BiometricPrompt.Builder(this).setTitle("Unlock notes").setAllowedAuthenticators(bm).build().authenticate(
                CancellationSignal(),
                mainExecutor,
                object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult) {
                        if (enable) {
                            w.prefs.edit().putBoolean("lock", true).apply()
                            w.mode = ""
                            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                        locked = false
                        val next = pendingFile
                        pendingFile = null
                        next?.invoke()
                    }
                }
            )
        } else {
            w.notify("This lock requires Android 11 or later")
        }
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        inputKind = state?.getString("input").orEmpty()
        outputKind = state?.getString("output").orEmpty()
        locked = w.prefs.getBoolean("lock", false)
        quick = intent.action == "android.intent.action.CREATE_NOTE" && getSystemService(KeyguardManager::class.java).isKeyguardLocked && !locked && Build.VERSION.SDK_INT >= 27
        if (quick && Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (locked)window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            PaperTheme(dynamic = w.dynamic) {
                Surface(Modifier.fillMaxSize(), color = base) {
                    if (quick && w.loaded) {
                        LockedPad(this, w)
                    } else if (locked) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Button({ authenticate() }) { Text("Unlock notes") } }
                    } else if (!w.loaded) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { if (w.warning == "")CircularProgressIndicator()else Text(w.warning) }
                    } else {
                        LaunchedEffect(Unit) {
                            if (!dismissed && state == null) {
                                dismissed = true
                                when (intent.action) {
                                    "android.intent.action.CREATE_NOTE" -> {
                                        w.newNote()
                                        w.sidebar = false
                                    }
                                    Intent.ACTION_VIEW, Intent.ACTION_SEND -> {
                                        val uri = intent.data ?: intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                                        if (uri != null) {
                                            if (intent.type?.startsWith("image") == true) {
                                                w.newNote("Image")
                                                receive(uri, "Image")
                                            } else {
                                                receive(uri, "PDF")
                                            }
                                        } else {
                                            intent.getStringExtra(Intent.EXTRA_TEXT)?.let {
                                                w.newNote("Shared text")
                                                w.add(Mark(Tool.Text, listOf(Dot(70f, 85f)), text = it.take(50000)))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (w.mode == "Diagnostics") {
                            BackHandler { w.mode = "" }
                            DeviceSettings(this, getString(R.string.app_name), metrics, Services)
                        } else {
                            Home(this, w)
                        }
                    }
                }
            }
        }
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("input", inputKind)
        outState.putString("output", outputKind)
        super.onSaveInstanceState(outState)
    }
    override fun onStop() {
        super.onStop()
        if (w.prefs.getBoolean("lock", false))locked = true
    }
    override fun onDestroy() {
        stopAudio()
        super.onDestroy()
    }
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (w.mode == "Diagnostics")metrics.observe(event)
        return super.dispatchTouchEvent(event)
    }
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (w.mode == "Diagnostics")metrics.observe(event)
        return super.dispatchGenericMotionEvent(event)
    }
    override fun onKeyShortcut(code: Int, e: KeyEvent): Boolean {
        if (!quick && !locked && e.isCtrlPressed && w.mode == "") {
            when (code) {
                KeyEvent.KEYCODE_Z -> w.undo(e.isShiftPressed)
                KeyEvent.KEYCODE_Y -> w.undo(true)
                KeyEvent.KEYCODE_N -> w.newNote()
                KeyEvent.KEYCODE_P -> w.choose(Tool.Pen)
                KeyEvent.KEYCODE_E -> w.choose(Tool.Erase)
                KeyEvent.KEYCODE_EQUALS -> w.sheet?.changeZoom(1.25f)
                KeyEvent.KEYCODE_MINUS -> w.sheet?.changeZoom(.8f)
                else -> return super.onKeyShortcut(code, e)
            }
            return true
        }
        return super.onKeyShortcut(code, e)
    }
}

@Composable private fun Pane(a: MainActivity, w: Workspace, b: Book, index: Int, right: Boolean, mod: Modifier) {
    val p = b.pages[index.coerceIn(b.pages.indices)]
    val focused = w.right == right
    val details = w.src.takeIf { focused }
    val hits = details?.words?.mapIndexedNotNull { i, word -> word.box.takeIf { i in w.selectedWords || w.pdfSearch.isNotBlank() && word.text.contains(w.pdfSearch, true) } }.orEmpty()
    fun focus() {
        if (!focused) {
            w.right = right
            w.selected = emptySet()
            w.src = null
            w.selectedWords = emptySet()
        }
    }
    Box(mod.background(Color.White)) {
        key(p.id, right) {
            AndroidView(factory = { ctx ->
                Sheet(ctx, w.v).apply {
                    if (Build.VERSION.SDK_INT >= 24) {
                        setOnDragListener { _, e ->
                            when (e.action) {
                                DragEvent.ACTION_DRAG_STARTED -> true
                                DragEvent.ACTION_DROP -> {
                                    focus()
                                    val data = e.clipData.getItemAt(0)
                                    if (data.uri != null) {
                                        val grant = a.requestDragAndDropPermissions(e)
                                        a.receive(data.uri, if (e.clipDescription.hasMimeType("application/pdf"))"PDF" else "Image")
                                        a.lifecycleScope.launch {
                                            delay(100000)
                                            grant?.release()
                                        }
                                    } else {
                                        data.text?.let { w.add(Mark(Tool.Text, listOf(Dot(80f, 100f)), text = it.toString())) }
                                    }
                                    true
                                }
                                else -> false
                            }
                        }
                    }
                }
            }, modifier = Modifier.fillMaxSize(), update = { sheet ->
                if (focused)w.sheet = sheet
                sheet.error = { w.notify(it) }
                sheet.active = {
                    focus()
                    w.sheet = sheet
                }
                sheet.ratio = { r -> w.modify(b.id, p.id, false) { it.copy(ratio = r) } }
                sheet.select = { w.selected = it }
                sheet.penPresence = w.palm
                sheet.onWriting = { w.live.begin(p.id) }
                sheet.onAbort = { w.live.cancel(p.id) }
                sheet.commit = { marks, m ->
                    w.stroke(b.id, p.id, marks, m)
                    w.books.find { it.id == b.id }?.pages?.find { it.id == p.id }?.let { sheet.page = it }
                }
                sheet.tap = { pt ->
                    val hit = p.marks.lastOrNull { it.box.contains(pt.x, pt.y, 9f) }
                    val link = details?.links?.find { it.box.contains(pt.x, pt.y, 4f) }
                    val word = details?.words?.indexOfFirst { it.box.contains(pt.x, pt.y, 4f) } ?: -1
                    when {
                        details != null && link != null -> if (link.text.startsWith("#"))w.go(b.pages.indexOfFirst { it.pdf == p.pdf && it.number == link.text.drop(1).toIntOrNull() })else a.visit(link.text)
                        word >= 0 -> w.selectedWords = if (word in w.selectedWords)w.selectedWords - word else w.selectedWords + word
                        hit?.tool == Tool.Image && hit.text.isNotBlank() && w.tools.kind == Tool.Hand -> {
                            w.editing = hit
                            w.editText = hit.text
                            w.mode = "Formula"
                        }
                        hit?.tool == Tool.Link && w.tools.kind == Tool.Hand -> a.visit(hit.text)
                        hit?.tool == Tool.Check -> w.update { page -> page.change(page.marks.map { if (it.id == hit.id)it.copy(text = if (it.text.startsWith("☐"))it.text.replaceFirst("☐", "☑")else it.text.replaceFirst("☑", "☐"))else it }) }
                        hit != null && b.audio.isNotEmpty() && w.tools.kind == Tool.Hand -> {
                            b.audio.filterKeys { it <= hit.time }.maxByOrNull { it.key }?.let { a.play(it.value, hit.time - it.key) }
                        }
                        hit?.isText == true -> w.editAt(hit.first, hit)
                        w.tools.kind != Tool.Hand && !w.tools.stylus || w.tools.kind in setOf(Tool.Text, Tool.Check, Tool.Link, Tool.Sticky, Tool.Heading, Tool.HandText, Tool.Table) -> w.editAt(pt)
                    }
                }
                sheet.update(p, w.tools, if (focused)w.selected else emptySet(), hits)
            })
        }
        val feedback = w.live.message(p.id)
        if (feedback.isNotBlank()) {
            Text(feedback, Modifier.align(Alignment.TopEnd).padding(12.dp).background(base, RoundedCornerShape(12.dp)).clickable { w.live.retry(b.id, p.id) }.padding(10.dp), fontSize = 13.sp, color = accent)
        }
        if (w.secondary != null) {
            Row(Modifier.align(Alignment.TopCenter).background(if (focused)chosen else base, RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)).clickable { focus() }.padding(horizontal = 12.dp, vertical = 5.dp)) {
                Text("${b.title}  ·  ${index + 1}", fontSize = 13.sp, color = inkColor, maxLines = 1)
            }
        }
    }
}

@Composable fun Home(a: MainActivity, w: Workspace) {
    val compact = LocalConfiguration.current.screenWidthDp < 690
    val book = w.book
    val p = w.page
    val two = w.secondary != null && !compact
    val drawer = w.sidebar && !w.fullscreen
    val scope = rememberCoroutineScope()
    BackHandler(w.mode != "" || w.fullscreen || !w.sidebar || w.selected.isNotEmpty() || w.src != null) {
        when {
            w.mode != "" -> w.mode = ""
            w.src != null -> w.src = null
            w.selected.isNotEmpty() -> w.selected = emptySet()
            w.fullscreen -> w.fullscreen = false
            else -> w.sidebar = true
        }
    }
    LaunchedEffect(compact) { if (compact)w.right = false }
    LaunchedEffect(Unit) {
        while (true) {
            val clips = withContext(Dispatchers.IO) { File(a.filesDir, "clips").listFiles()?.filter { it.extension == "m4a" }.orEmpty() }
            for (f in clips) {
                val b = w.books.find { it.id == f.name.substringBefore('.') } ?: continue
                val time = f.nameWithoutExtension.substringAfter('.').toLongOrNull() ?: continue
                runCatching {
                    val hash = withContext(Dispatchers.IO) { f.inputStream().use { w.v.ingest(it) } }
                    val current = w.books.find { it.id == b.id } ?: b
                    w.replace(current.copy(audio = current.audio + (time to hash)))
                    f.delete()
                }.onFailure { w.notify("Audio clip could not be saved") }
            }
            if (AudioCapture.message.isNotEmpty()) {
                w.notify(AudioCapture.message)
                AudioCapture.message = ""
            }
            w.status = if (AudioCapture.owner.isEmpty())"" else "Recording   ${(now() - AudioCapture.started) / 1000}s"
            delay(1000)
        }
    }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (w.warning.isNotBlank())Text(w.warning, color = MaterialTheme.colorScheme.error)
        Row(Modifier.weight(1f)) {
            if (drawer) {
                if (w.folders && !compact && LocalConfiguration.current.screenWidthDp >= 930)Folders(w)
                Sidebar(w, compact)
            }
            if (!(compact && drawer)) {
                if (book == null || p == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Button({ w.newNote() }) { Text("New note") } }
                } else {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        if (!w.fullscreen) {
                            Row(Modifier.fillMaxWidth().height(55.dp).padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Btn("list", "Toggle notes", accent, drawer) { w.sidebar = !w.sidebar }
                                Btn("undo", "Undo") { w.undo() }
                                if (!compact)Btn("redo", "Redo") { w.undo(true) }
                                Text(book.title, Modifier.weight(1f).clickable { w.mode = "Note" }.padding(horizontal = 5.dp, vertical = 10.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (!compact && LocalConfiguration.current.screenWidthDp > 930) {
                                    Text("Aa", Modifier.clickable { w.mode = "Type" }.padding(10.dp), fontSize = 20.sp, fontWeight = FontWeight.Medium)
                                    Btn("check", "Checklist") {
                                        w.choose(Tool.Check)
                                        w.editAt(Dot(85f, 130f))
                                    }
                                    Btn("clip", "Insert") { w.mode = "Insert" }
                                    Btn("mic", "Audio notes", if (w.status != "")Color.Red else inkColor) { w.mode = "Audio" }
                                    Btn("split", "Split view", on = two) { w.mode = "Split" }
                                    Btn("ai", "Writing assistant") { w.mode = "Assistant" }
                                }
                                Btn("share", "Export", accent) { w.mode = "Export" }
                                Btn("more", "More actions", accent) { w.mode = "More" }
                                if (!drawer)Btn("new", "New note", accent) { w.newNote() }
                            }
                            Rule()
                        }
                        if (w.dockTop && !w.fullscreen)Box(Modifier.align(Alignment.CenterHorizontally)) { Dock(w) }
                        if (w.selected.isNotEmpty())Selection(w)
                        if (w.src != null)PdfControls(w)
                        if (w.busy != "" || w.status != "") {
                            Text(listOf(w.busy, w.status).filter { it != "" }.joinToString("   ·   "), color = accent, modifier = Modifier.align(Alignment.CenterHorizontally).clickable { if (w.status != "")a.record() }.padding(4.dp), maxLines = 1)
                        }
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                            val px = constraints.maxWidth
                            Row(Modifier.fillMaxSize()) {
                                Pane(a, w, w.primary!!, w.pageNo, false, Modifier.weight(if (two)w.fraction else 1f).fillMaxHeight())
                                if (two) {
                                    Box(
                                        Modifier.fillMaxHeight().width(12.dp).background(rail).pointerInput(px) {
                                            detectDragGestures(onDragEnd = { w.prefs.edit().putFloat("fraction" + w.bookId, w.fraction).apply() }) { change, d ->
                                                change.consume()
                                                w.fraction = (w.fraction + d.x / px).coerceIn(.27f, .73f)
                                            }
                                        },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(Modifier.size(4.dp, 52.dp).background(subtle, RoundedCornerShape(4.dp)))
                                    }
                                    Pane(a, w, w.secondary!!, w.otherNo, true, Modifier.weight(1 - w.fraction).fillMaxHeight())
                                }
                            }
                            if (!w.fullscreen && !w.dockTop)Box(Modifier.align(Alignment.BottomCenter)) { Dock(w) }
                            if (w.fullscreen)Box(Modifier.align(Alignment.TopEnd).background(base)) { Btn("close", "Exit focus") { w.fullscreen = false } }
                        }
                        if (!w.fullscreen) {
                            Rule()
                            Row(Modifier.height(43.dp).fillMaxWidth().padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Btn("pages", "Page thumbnails", accent, size = 19) { w.mode = "Pages" }
                                Btn("left", "Previous page", size = 17) { w.go((if (w.right)w.otherNo else w.pageNo) - 1) }
                                Text("${book.pages.indexOf(p) + 1} / ${book.pages.size}", Modifier.clickable { w.mode = "Pages" }.padding(5.dp), fontSize = 13.sp)
                                Btn("right", "Next page", size = 17) { w.go((if (w.right)w.otherNo else w.pageNo) + 1) }
                                Btn("plus", "Insert page", accent, size = 19) { w.mode = "Paper" }
                                Spacer(Modifier.weight(1f))
                                if (!compact) {
                                    if (p.pdf != "")TextButton({ w.inspectPage() }) { Text("PDF text & forms") }
                                    TextButton({ w.mode = "Pens" }) { Text(w.tools.kind.label, fontSize = 13.sp) }
                                }
                                Btn("expand", "Focus mode", size = 18) { w.fullscreen = true }
                            }
                        }
                    }
                }
            }
        }
    }
    if (w.mode != "")Panels(a, w)
}
