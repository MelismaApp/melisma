package com.melisma.app.dream

import android.service.dreams.DreamService
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.melisma.app.MelismaApp
import com.melisma.app.media.MediaNotificationListener
import com.melisma.app.ui.theme.MelismaTheme

/**
 * The lyrics as the device's screensaver: what is playing if something is, and a clock if not.
 *
 * Any press ends it, which is the system's own doing: the dream is not interactive, so nothing
 * here has to be reached with a remote. Only the system can start it, by the permission it declares.
 */
class LyricsDreamService : DreamService(), SavedStateRegistryOwner {

    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    init {
        // While still initialising, which is the only time it may be. See MelismaSession.
        savedState.performRestore(null)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = true
        val app = (applicationContext as MelismaApp).container
        registry.currentState = Lifecycle.State.CREATED
        val view = ComposeView(this).apply {
            setContent { MelismaTheme { DreamContent(app) } }
        }
        // The window's own view is where Compose looks for them.
        for (owned in listOf(window.decorView, view as View)) {
            owned.setViewTreeLifecycleOwner(this)
            owned.setViewTreeSavedStateRegistryOwner(this)
        }
        setContentView(view)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.insetsController?.let {
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                it.hide(WindowInsets.Type.systemBars())
            }
        }
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        val app = (applicationContext as MelismaApp).container
        app.dreaming = true
        // As a car does: the listener may have been let go hours ago.
        MediaNotificationListener.rebind(this)
        app.media.refresh()
        app.media.start()
        registry.currentState = Lifecycle.State.RESUMED
    }

    override fun onDreamingStopped() {
        (applicationContext as MelismaApp).container.dreaming = false
        // Ended by a press, it has lost its window by now and is over already; there is no way back.
        if (registry.currentState != Lifecycle.State.DESTROYED) registry.currentState = Lifecycle.State.CREATED
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        registry.currentState = Lifecycle.State.DESTROYED
        super.onDetachedFromWindow()
    }
}
