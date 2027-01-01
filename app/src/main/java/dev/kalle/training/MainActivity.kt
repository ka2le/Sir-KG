package dev.kalle.training

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    lateinit var store: Store
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLanguage.load(this)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        store = FloatingWorkoutService.sharedStore ?: Store(applicationContext)
        setContent { LanguageContent { TrainingTheme { TrainingApp(store) } } }
    }

    override fun onStart() {
        super.onStart()
        if (FloatingWorkoutService.visible) stopService(Intent(this, FloatingWorkoutService::class.java))
    }
    // A value slid just before leaving is saved now rather than after its short settle delay.
    override fun onStop() { store.flush(); super.onStop() }
}
