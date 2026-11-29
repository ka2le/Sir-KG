package dev.kalle.training

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Night = Color(0xFF101713)
val Panel = Color(0xFF19251E)
val Mint = Color(0xFF9DE7BA)
val Ink = Color(0xFFE8ECE4)
val Quiet = Color(0xFFA8B6AC)
val Mono = FontFamily(Font(R.font.plex_mono_regular))
val Sans = FontFamily(Font(R.font.instrument_sans_regular),Font(R.font.instrument_sans_semibold,FontWeight.SemiBold))
class MainActivity: ComponentActivity() {
    lateinit var store: Store
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); enableEdgeToEdge(statusBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),navigationBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)); store = Store(this); setContent { TrainingTheme { TrainingApp(store) } } }
}
@Composable fun TrainingTheme(content: @Composable () -> Unit) { MaterialTheme(colorScheme = darkColorScheme(primary=Mint,onPrimary=Night,background=Night,surface=Night,surfaceContainer=Panel,onSurface=Ink,onSurfaceVariant=Quiet,outline=Color(0xFF43564A),error=Color(0xFFFFB7AA)),typography=Typography(bodyLarge=Typography().bodyLarge.copy(fontFamily=Sans),bodyMedium=Typography().bodyMedium.copy(fontFamily=Sans),titleLarge=Typography().titleLarge.copy(fontFamily=Sans),headlineLarge=Typography().headlineLarge.copy(fontFamily=Sans,fontWeight=FontWeight.SemiBold),labelLarge=Typography().labelLarge.copy(fontFamily=Sans,fontSize=15.sp)),content=content) }

