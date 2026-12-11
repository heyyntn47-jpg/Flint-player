// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.flint.player.data.Prefs
import com.flint.player.data.UriAccess
import com.flint.player.navigation.FlintNavHost
import com.flint.player.onboarding.WelcomeScreen
import com.flint.player.player.PlayerSession
import com.flint.player.player.PipController
import com.flint.player.ui.FlintTheme
import com.flint.player.ui.LocalOverlayHost
import com.flint.player.ui.autoFitFactor
import com.flint.player.ui.OverlayHost
import com.flint.player.ui.pageBackground
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private var incomingUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Draw edge to edge, with transparent bars and no forced contrast scrim
        window.statusBarColor = AndroidColor.TRANSPARENT
        window.navigationBarColor = AndroidColor.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        applyCutoutMode()
        keepStatusBarHidden()

        incomingUri = intent?.data
        UriAccess.keepReadAccess(this, intent)

        setContent {
            // The whole app (dialogs and menus too) lays out with the chosen dpi; 0 keeps the phone's own
            val systemDensity = LocalDensity.current
            val chosenDpi = Prefs.appDpi
            val smallestDp = LocalConfiguration.current.smallestScreenWidthDp
            val appDensity = if (chosenDpi > 0) {
                Density(chosenDpi / 160f, systemDensity.fontScale)
            } else {
                // Fit to the screen: the same on-screen size on small and big phones
                Density(systemDensity.density * autoFitFactor(smallestDp), systemDensity.fontScale)
            }
            CompositionLocalProvider(LocalDensity provides appDensity) {
            FlintTheme {
                val overlayHost = remember { OverlayHost() }

                // Some phones show the status bar while the keyboard opens or closes: apply the setting again
                // Read through derivedStateOf so only the open/closed flip recomposes, not every frame
                val ime = WindowInsets.ime
                val density = LocalDensity.current
                val imeVisible by remember { derivedStateOf { ime.getBottom(density) > 0 } }
                LaunchedEffect(imeVisible) {
                    if (!PlayerSession.active) {
                        applyStatusBar()
                        delay(120)
                        applyStatusBar()
                        delay(400)
                        applyStatusBar()
                    }
                }

                // The root draws the plain page color;
                // the player turns it black
                Surface(
                    // While the player shows, everything behind it is plain black, including the
                    // strip under a notch or punch hole, so no theme color peeks out at the edge
                    modifier = Modifier.fillMaxSize().let {
                        if (PlayerSession.active) it.background(Color.Black) else it.pageBackground()
                    },
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {
                    CompositionLocalProvider(LocalOverlayHost provides overlayHost) {
                        // The keyboard never resizes or moves anything in the app
                        Box(Modifier.fillMaxSize().consumeWindowInsets(WindowInsets.ime)) {
                            // The notch padding for side cutouts lives inside the Home and Settings
                            // pages (FlintNavHost), so the player can draw edge to edge
                            // The app starts only once the welcome pages are finished, so the
                            // library already sees the permissions that were just allowed
                            if (Prefs.onboarded) {
                                FlintNavHost(
                                    activity = this@MainActivity,
                                    incomingUri = incomingUri,
                                    onIncomingHandled = { incomingUri = null }
                                )
                            }
                            var welcomeShown by remember { mutableStateOf(!Prefs.onboarded) }
                            if (welcomeShown) {
                                WelcomeScreen(
                                    onDone = { Prefs.finishOnboarding() },
                                    onExited = { welcomeShown = false }
                                )
                            }

                            // Dialogs and menus are drawn here, on top of everything
                            overlayHost.Render()
                        }
                    }
                }
            }
            }
        }

        applyStatusBar()
    }

    /**
     * Lets the app draw into the camera-notch / punch-hole area on every phone shape.
     * Some phones reset this when the window changes, so it is applied again on resume and focus.
     */
    private fun applyCutoutMode() {
        if (Build.VERSION.SDK_INT < 28) return
        val mode = if (Build.VERSION.SDK_INT >= 30) {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        val attrs = window.attributes
        if (attrs.layoutInDisplayCutoutMode != mode) {
            attrs.layoutInDisplayCutoutMode = mode
            window.attributes = attrs
        }
    }

    private var imeWasVisible = false
    private var lastImeChange = 0L

    /**
     * Some phones show the status bar when the keyboard opens and leave it there. Watch the window
     * insets and hide it again right away while the keyboard is up, and for a moment after it
     * closes. A deliberate swipe-down peek at other times is left alone.
     */
    private fun keepStatusBarHidden() {
        ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { view, insets ->
            val result = ViewCompat.onApplyWindowInsets(view, insets)
            val imeNow = insets.isVisible(WindowInsetsCompat.Type.ime())
            val now = SystemClock.uptimeMillis()
            if (imeNow != imeWasVisible) {
                imeWasVisible = imeNow
                lastImeChange = now
            }
            val keyboardRecently = imeNow || now - lastImeChange < 1_200L
            if (Prefs.hideStatusBar && keyboardRecently &&
                insets.isVisible(WindowInsetsCompat.Type.statusBars())
            ) {
                view.post { applySystemBars() }
            }
            result
        }
    }

    /**
     * Re-applies the right bar state for the current screen: everything hidden while the
     * player is showing, otherwise the status bar follows the setting.
     */
    fun applySystemBars() {
        if (PlayerSession.active) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            applyStatusBar()
        }
    }

    /** Hides or shows the status bar, following the setting. A swipe from the top peeks at it. */
    fun applyStatusBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (Prefs.hideStatusBar) {
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onResume() {
        super.onResume()
        applyCutoutMode()
        applySystemBars()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyCutoutMode()
            applySystemBars()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let { incomingUri = it }
        UriAccess.keepReadAccess(this, intent)
    }

    // Pressing Home while a video plays shrinks it into a floating window
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        PipController.onUserLeaveHint(this)
    }
}