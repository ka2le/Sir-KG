package dev.kalle.training

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.*
import android.view.WindowManager.LayoutParams as Params
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.*
import androidx.savedstate.*
import kotlin.math.roundToInt

private fun floatingTitle() = uiText("Floating workout", "Flytande pass")

/** Wait for the window to be accepted before sending the workout to the background. */
@Composable
internal fun FloatingWorkoutRequest(store: Store, requested: Boolean, dismiss: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var opening by rememberSaveable { mutableStateOf(false) }
    fun open() {
        dismiss()
        opening = true
        FloatingWorkoutService.start(context, store)
    }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Settings.canDrawOverlays(context)) open()
    }
    val failure = FloatingWorkoutService.failure
    val visible = FloatingWorkoutService.visible
    LaunchedEffect(visible, failure) {
        if (opening && visible) activity?.moveTaskToBack(true)
        if (visible || failure != null) opening = false
    }
    if (!requested && failure == null) return
    if (failure == null && Settings.canDrawOverlays(context)) {
        LaunchedEffect(Unit) { open() }
        return
    }
    fun cancel() {
        dismiss()
        FloatingWorkoutService.failure = null
    }
    AlertDialog(onDismissRequest = ::cancel, containerColor = Panel, shape = CardShape,
        title = { Text(floatingTitle()) },
        text = { Text(failure ?: uiText(
            "To keep your next set visible, select Sir Kg in Android settings, allow “Display over other apps” and return here.",
            "Välj Sir Kg i Androids inställningar, tillåt ”Visa över andra appar” och gå tillbaka hit för att se nästa set.")) },
        confirmButton = {
            QuietAction(if (failure == null) uiText("Open settings", "Öppna inställningar") else uiText("Retry", "Försök igen")) {
                cancel()
                if (Settings.canDrawOverlays(context)) open() else try {
                    settings.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                } catch (e: RuntimeException) {
                    FloatingWorkoutService.failure = uiText("Open Display over other apps in Android settings.",
                        "Öppna Visa över andra appar i Androids inställningar.") + " " + e.message.orEmpty()
                }
            }
        },
        dismissButton = { QuietAction(uiText("Cancel", "Avbryt"), color = Ink, action = ::cancel) })
}

/** Only holds the activity's Store (no activity reference) for the lifetime of this user request. */
class FloatingWorkoutService : Service(), SavedStateRegistryOwner {
    companion object {
        private const val CHANNEL = "floating_workout"
        var sharedStore: Store? = null
            private set
        var visible by mutableStateOf(false)
            private set
        var failure by mutableStateOf<String?>(null)

        fun start(context: Context, store: Store) {
            sharedStore = store
            try {
                context.startForegroundService(Intent(context, FloatingWorkoutService::class.java))
            } catch (e: RuntimeException) {
                failed(e)
            }
        }

        private fun failed(e: RuntimeException) {
            sharedStore = null
            failure = uiText("Can't open floating workout.", "Det gick inte att öppna det flytande passet.") + " " + e.message.orEmpty()
        }
    }

    private val registry = SavedStateRegistryController.create(this)
    override val savedStateRegistry get() = registry.savedStateRegistry
    override val lifecycle = LifecycleRegistry(this)
    private var window: WorkoutWindow? = null
    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        registry.performRestore(null)
        lifecycle.currentState = Lifecycle.State.CREATED
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val store = sharedStore
        if (intent?.action == "close" || store == null) {
            stopSelf()
        } else if (window == null) {
            try {
                startForeground(1, notification())
                check(Settings.canDrawOverlays(this)) { uiText("Allow display over other apps.", "Tillåt visning över andra appar.") }
                val context = if (Build.VERSION.SDK_INT >= 30) {
                    val display = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
                    createDisplayContext(display).createWindowContext(Params.TYPE_APPLICATION_OVERLAY, null)
                } else this
                lifecycle.currentState = Lifecycle.State.RESUMED
                window = WorkoutWindow(context, this, store).also { it.show() }
                visible = true
            } catch (e: RuntimeException) {
                failed(e)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, floatingTitle(), NotificationManager.IMPORTANCE_LOW)
        )
        val close = PendingIntent.getService(this, 0, Intent(this, javaClass).setAction("close"), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_workout)
            .setContentTitle(floatingTitle())
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, uiText("Close", "Stäng"), close).build())
            .build()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        window?.fitDisplay()
    }

    override fun onDestroy() {
        visible = false
        window?.remove()
        lifecycle.currentState = Lifecycle.State.DESTROYED
        sharedStore?.flush()
        sharedStore = null
        super.onDestroy()
    }
}

private class WorkoutWindow(context: Context, service: FloatingWorkoutService, store: Store) : FrameLayout(context) {
    private val manager = context.getSystemService(WindowManager::class.java)
    private val params = Params(0, Params.WRAP_CONTENT, Params.TYPE_APPLICATION_OVERLAY,
        Params.FLAG_NOT_TOUCH_MODAL or Params.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        softInputMode = Params.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        title = floatingTitle()
    }
    private val target = mutableStateOf<EditTarget?>(null)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
    private var availableWidth = 0
    private var availableHeight = 0
    private var preferredWidth = dp(336)

    init {
        setViewTreeLifecycleOwner(service)
        setViewTreeSavedStateRegistryOwner(service)
        addView(ComposeView(context).apply {
            setContent {
                val editing = target.value != null
                LaunchedEffect(editing) { updateFocus(editing) }
                LanguageContent {
                    TrainingTheme {
                        FloatingWorkout(store, target, ::move, service::stopSelf, ::returnToWorkout, ::resizeWidth)
                    }
                }
            }
        })
    }

    fun show() {
        fitDisplay()
        params.x = (availableWidth - params.width) / 2
        params.y = dp(64)
        manager.addView(this, params)
        if (Build.VERSION.SDK_INT >= 33) {
            findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) { target.value = null }
        }
    }

    private fun returnToWorkout() {
        // The activity stops this service onStart. Keep the workout usable if Android blocks the launch.
        try {
            context.startActivity(Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        } catch (_: RuntimeException) {
            Toast.makeText(context, uiText("Open Sir Kg to return to the workout.",
                "Öppna Sir Kg för att återgå till passet."), Toast.LENGTH_SHORT).show()
        }
    }

    fun fitDisplay() {
        if (Build.VERSION.SDK_INT >= 30) {
            val metrics = manager.currentWindowMetrics
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            availableWidth = metrics.bounds.width() - insets.left - insets.right
            availableHeight = metrics.bounds.height() - insets.top - insets.bottom
        } else {
            availableWidth = resources.displayMetrics.widthPixels
            availableHeight = resources.displayMetrics.heightPixels
        }
        params.width = preferredWidth.coerceAtMost(availableWidth)
        move(0f, 0f)
    }

    private fun resizeWidth(dx: Float) {
        if (dx == 0f) return
        preferredWidth = (params.width + dx).roundToInt().coerceIn(minOf(dp(296), availableWidth), availableWidth)
        params.width = preferredWidth
        move(0f, 0f)
    }

    private fun move(dx: Float, dy: Float) {
        params.x = (params.x + dx).roundToInt().coerceIn(0, (availableWidth - params.width).coerceAtLeast(0))
        params.y = (params.y + dy).roundToInt().coerceIn(0, (availableHeight - height).coerceAtLeast(0))
        if (isAttachedToWindow) manager.updateViewLayout(this, params)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Opening a tape, revealing another set or rotating can push the controls past the edge.
        if (params.y + h > availableHeight && params.y > 0) post { move(0f, 0f) }
    }

    private fun updateFocus(editing: Boolean) {
        if (!isAttachedToWindow) return
        params.flags = Params.FLAG_NOT_TOUCH_MODAL or
            if (editing) Params.FLAG_WATCH_OUTSIDE_TOUCH else Params.FLAG_NOT_FOCUSABLE
        manager.updateViewLayout(this, params)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) target.value = null
        return super.dispatchTouchEvent(event)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (event.action == KeyEvent.ACTION_UP) target.value = null
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    fun remove() = manager.removeViewImmediate(this)
}
