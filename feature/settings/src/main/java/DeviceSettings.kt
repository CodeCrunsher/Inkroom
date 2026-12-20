package studio.paper.feature.settings

import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowWidthSizeClass
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import studio.paper.core.ink.ProbePad
import studio.paper.core.recognition.*
import studio.paper.core.ui.Paper
import studio.paper.core.ui.SectionLabel

@Composable
fun DeviceSettings(activity: Activity, name: String, metrics: Metrics, services: DeviceServices) {
    var about by rememberSaveable { mutableStateOf(false) }
    BackHandler(about) { about = false }
    Scaffold { inset ->
        Column(Modifier.padding(inset).fillMaxSize().padding(horizontal = 20.dp)) {
            TextButton(onClick = { about = false }, enabled = about) {
                Text(if (about) "‹  Settings" else name)
            }
            Text(if (about) "About device" else "Settings", style = Paper.title)
            Spacer(Modifier.height(Paper.gap))
            if (!about) {
                Surface(onClick = { about = true }, shape = Paper.corner, modifier = Modifier.fillMaxWidth()) {
                    ListItem(
                        headlineContent = { Text("About device") },
                        supportingContent = { Text("Check your display, pen and handwriting support") },
                        trailingContent = { Text("›") }
                    )
                }
                SectionLabel("Phase 0  /  Device diagnostics")
                Text("The writing pad is temporary. It does not save notes or recordings.")
                if (services.handwriting != null) {
                    Text("This Lab build includes Google ML Kit. Google may receive SDK diagnostics. Downloading the English model requires Wi-Fi. Recognition runs on this device.", Modifier.padding(top = 12.dp))
                }
            } else {
                val wide = currentWindowAdaptiveInfo().windowSizeClass.windowWidthSizeClass == WindowWidthSizeClass.EXPANDED
                val info: @Composable () -> Unit = { About(activity, metrics, services) }
                val pad: @Composable () -> Unit = { WritingTest(services.handwriting) }
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Paper.gap)) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { info() }
                        Column(Modifier.weight(1.4f).verticalScroll(rememberScrollState())) { pad() }
                    }
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        info()
                        pad()
                    }
                }
            }
        }
    }
}

@Composable
private fun About(activity: Activity, metrics: Metrics, services: DeviceServices) {
    val config = LocalConfiguration.current
    val dm = activity.resources.displayMetrics

    @Suppress("DEPRECATION")
    val display = activity.windowManager.defaultDisplay
    var report by remember { mutableStateOf(metrics.report()) }
    var rate by remember { mutableFloatStateOf(display.refreshRate) }
    var nano by remember { mutableStateOf("Checking…") }
    var attempt by remember { mutableIntStateOf(0) }
    DisposableEffect(metrics) {
        val stop = if (Build.VERSION.SDK_INT >= 24) metrics.listen(activity.window) else null
        onDispose { stop?.invoke() }
    }
    LaunchedEffect(display) {
        while (true) {
            delay(350)
            rate = display.refreshRate
            report = metrics.report()
        }
    }
    LaunchedEffect(attempt) {
        nano = "Checking…"
        nano = try {
            withTimeout(12000) { services.nanoStatus() }
        } catch (_: TimeoutCancellationException) {
            "Timed out"
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            "Could not check. Verify Google services and retry."
        }
    }
    SectionLabel("${Build.MANUFACTURER}  ${Build.MODEL}")
    Text("Android ${Build.VERSION.RELEASE}  ·  API ${Build.VERSION.SDK_INT}")
    Text("${display.mode.physicalWidth} × ${display.mode.physicalHeight} px  ·  ${dm.densityDpi} dpi")
    Text("Window ${config.screenWidthDp} × ${config.screenHeightDp} dp")
    Text("%.1f Hz  ·  %.2f ms per frame".format(rate, 1000f / rate.coerceAtLeast(1f)))
    SectionLabel("Pen signals")
    Text(report)
    Text(
        "A dash means no event has been observed yet. Frame time measures app drawing, not tip latency.",
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(vertical = 8.dp)
    )
    SectionLabel("Gemini Nano  /  Prompt API")
    Text(nano)
    if (services.handwriting != null) TextButton(onClick = { attempt++ }) { Text("Check again") }
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun WritingTest(engine: HandwritingRecognizer?) {
    var writing by remember { mutableStateOf<Writing>(emptyList()) }
    var stylusOnly by remember { mutableStateOf(true) }
    var reset by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Checking English model…") }
    val trials = remember { mutableStateListOf<Trial>() }
    val scope = rememberCoroutineScope()
    fun clear() {
        reset++
        writing = emptyList()
    }
    fun runTest(pending: String, action: suspend () -> String) {
        busy = true
        message = pending
        scope.launch {
            try {
                message = withTimeout(120000) { action() }
            } catch (_: TimeoutCancellationException) {
                message = "Timed out. Check model status and retry."
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                message = "Could not complete this test. Check Wi-Fi and Google Play services."
            } finally {
                busy = false
            }
        }
    }
    fun check() {
        if (engine != null) {
            runTest("Checking model…") {
                ready = engine.ready()
                if (ready) "English (US) ready offline" else "English (US) not installed"
            }
        }
    }
    LaunchedEffect(engine) { check() }
    SectionLabel("Pressure pen  /  ${writing.size} strokes")
    Text(
        if (engine == null) {
            "Draw loops, vary pressure, then hover and press the side button."
        } else {
            prompts.getOrNull(trials.size)?.let { "Write sample ${trials.size + 1} of ${prompts.size}     $it" } ?: "Sample set complete"
        }
    )
    Spacer(Modifier.height(12.dp))
    ProbePad(Modifier.fillMaxWidth().height(238.dp), stylusOnly, reset) { writing = it }
    Row {
        FilterChip(stylusOnly, { stylusOnly = !stylusOnly }, label = { Text("Stylus only") })
        TextButton(onClick = { clear() }, enabled = !busy) { Text("Clear pad") }
    }
    if (writing.size >= 100) Text("Test pad full. Clear to continue.")
    if (engine != null) {
        Text(message)
        if (!ready) {
            Button(enabled = !busy, onClick = {
                runTest("Downloading over Wi-Fi…") {
                    engine.download()
                    ready = engine.ready()
                    if (ready) "English (US) ready offline" else "Download pending"
                }
            }) { Text("Download English over Wi-Fi") }
            TextButton(enabled = !busy, onClick = { check() }) { Text("Refresh status") }
        } else if (trials.size < prompts.size) {
            Button(enabled = !busy && writing.isNotEmpty(), onClick = {
                val snapshot = writing
                runTest("Recognizing locally…") {
                    val result = Trial(prompts[trials.size], engine.recognize(snapshot))
                    trials.add(result)
                    clear()
                    "Read “${result.output}” for “${result.prompt}”"
                }
            }) { Text("Score sample and clear") }
        }
        if (trials.isNotEmpty()) {
            Text("Exact ${trials.count { it.exact }}/${trials.size}   ·   Normalized ${trials.count { it.normalized }}/${trials.size}")
            trials.filterNot { it.exact }.forEach { Text("${it.prompt} → ${it.output}") }
            TextButton(enabled = !busy, onClick = {
                trials.clear()
                clear()
                check()
            }) { Text("Start again") }
        }
    }
    Spacer(Modifier.height(32.dp))
}
