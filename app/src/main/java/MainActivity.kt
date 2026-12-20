package studio.paper.app

import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import studio.paper.core.ui.PaperTheme
import studio.paper.feature.settings.DeviceSettings
import studio.paper.feature.settings.Metrics

class MainActivity : ComponentActivity() {
    private val metrics = Metrics()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PaperTheme { DeviceSettings(this, getString(R.string.app_name), metrics, Services) }
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        metrics.observe(event)
        return super.dispatchTouchEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        metrics.observe(event)
        return super.dispatchGenericMotionEvent(event)
    }
}
