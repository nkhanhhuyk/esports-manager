package dev.uem.em

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import dev.uem.em.ui.AppRoot
import dev.uem.em.ui.GameVm

class MainActivity : ComponentActivity() {
    // One game state for the whole process (see App.viewModelStore): a new activity finds the career that is open.
    private val vm: GameVm by lazy { gameVm(application) }
    /** The game itself is on (not the plain page of a start that keeps failing, see [StartGuard]). */
    private var game = false

    companion object {
        /**
         * The app's game state, made (once per process) for this Application. A factory of its own: the shared one
         * (`AndroidViewModelFactory.getInstance`) keeps the first Application it was ever given, which in tests that
         * start the app many times in one JVM is an earlier, finished one (with another files folder).
         */
        fun gameVm(app: android.app.Application): GameVm =
            androidx.lifecycle.ViewModelProvider(app as App, androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory(app))[GameVm::class.java]
    }
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        App.englishNumbers()
        if (StartGuard.stuck(this)) { setContentView(StartGuard.page(this) { recreate() }); return }
        game = true
        edgeToEdge(dark = true)
        vm.beforeSim = { askNotifications() }
        setContent { AppRoot(vm) { finish() } }
        // (Android gives a rebuilt activity its first intent again: that tap was answered.)
        if (savedInstanceState == null) fromWidget(intent)
    }

    override fun onNewIntent(intent: android.content.Intent) { super.onNewIntent(intent); setIntent(intent); if (game) fromWidget(intent) }

    /** A tap on the widget: its career, at the match or the messages that were tapped. */
    private fun fromWidget(i: android.content.Intent?) {
        val slot = i?.getStringExtra(dev.uem.em.widget.CareerWidget.SLOT)?.takeIf { it.isNotEmpty() } ?: return
        vm.fromWidget(slot, i.getStringExtra(dev.uem.em.widget.CareerWidget.PAGE).orEmpty())
        i.removeExtra(dev.uem.em.widget.CareerWidget.SLOT)
    }

    override fun onDestroy() {
        if (game) vm.beforeSim = null
        super.onDestroy()
    }

    /**
     * Android 13+: the first simulation asks (once) to show notifications, so the progress of a run continuing
     * with the screen off is visible. The run keeps going whatever the answer.
     */
    private fun askNotifications() {
        if (Build.VERSION.SDK_INT < 33) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        val p = getSharedPreferences("uem", MODE_PRIVATE)
        if (p.getBoolean("notifyAsked", false)) return
        p.edit().putBoolean("notifyAsked", true).apply()
        runCatching { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }

    /**
     * Draw under the status and navigation bars and into display cutouts in every orientation, so the
     * game fills the whole screen (the bars are transparent; the UI pads its content by the insets).
     */
    fun edgeToEdge(dark: Boolean) {
        val bar = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
        if (Build.VERSION.SDK_INT >= 29) { window.isNavigationBarContrastEnforced = false; window.isStatusBarContrastEnforced = false }
        if (Build.VERSION.SDK_INT >= 30) window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS }
        else if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
    }

    override fun onStart() {
        super.onStart()
        App.inFront = true
        // Whoever opens the game sees that the simulation is over.
        SimNotice.clear(this)
    }

    override fun onResume() {
        super.onResume()
        // Settings → Performance log: frame times and the ten-second rows while the game is on screen.
        if (game) PerfLog.attach(this)
    }

    override fun onPause() {
        if (game) PerfLog.detach(this)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        App.inFront = false
        // Leaving the app (screen off, another app, Home): remember the open save so the game reopens it if Android
        // ends the app in the background, and save progress (right away, or when a running simulation ends).
        if (game && vm.world != null) {
            vm.rememberSession()
            // A simulation keeps running in the background (SimService): it saves at the end of the day it is on (so a
            // long run is not lost if Android ends the app later) and again when it ends.
            if (vm.busy == null && vm.sim == null) { if (vm.unsaved) vm.save(silent = true) }
            else { vm.saveWhenIdle = true; if (vm.sim != null) vm.save(silent = true) }
            if (vm.busy == null && vm.sim == null) vm.refreshWidget(always = true)
        }
    }
}
