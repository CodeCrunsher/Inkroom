package studio.paper.core.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Paper {
    val jade = Color(0xFF10594F)
    val ink = Color(0xFF213438)
    val sheet = Color(0xFFFFFEF9)
    val linen = Color(0xFFF4F4EF)
    val mint = Color(0xFFD7EEE5)
    val ochre = Color(0xFFFFDB88)
    val gap = 16.dp
    val corner = RoundedCornerShape(20.dp)
    val title = TextStyle(fontFamily = FontFamily.Serif, fontSize = 32.sp, lineHeight = 40.sp)
}

@Composable
fun PaperTheme(dark: Boolean = isSystemInDarkTheme(), dynamic: Boolean = false, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = when {
        dynamic && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(primary = Color(0xFF9DDECD), background = Color(0xFF101A1B), surface = Color(0xFF172526))
        else -> lightColorScheme(
            primary = Paper.jade,
            onPrimary = Color.White,
            background = Paper.linen,
            surface = Paper.sheet,
            onSurface = Paper.ink,
            onBackground = Paper.ink,
            secondaryContainer = Paper.mint
        )
    }
    MaterialTheme(
        colorScheme = colors,
        typography = Typography(headlineLarge = Paper.title),
        shapes = Shapes(large = Paper.corner),
        content = content
    )
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text,
        Modifier.padding(vertical = 8.dp),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleMedium
    )
}
