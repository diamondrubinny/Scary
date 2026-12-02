// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary

import io.github.diamondrubinny.scary.remote.PhoneRemoteServer
import io.github.diamondrubinny.scary.launch.HomeButtonService
import io.github.diamondrubinny.scary.core.remote.RemoteProtocol.Command
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.diamondrubinny.scary.audio.AmbientPlayer
import io.github.diamondrubinny.scary.core.catalog.Mood
import io.github.diamondrubinny.scary.core.model.Language
import io.github.diamondrubinny.scary.core.stability.KeyBacklog
import io.github.diamondrubinny.scary.data.LanguageStore
import io.github.diamondrubinny.scary.ui.theme.ScaryFonts
import io.github.diamondrubinny.scary.launch.HomeRole
import io.github.diamondrubinny.scary.stability.CrashGuard
import io.github.diamondrubinny.scary.stability.HealthLog
import io.github.diamondrubinny.scary.ui.home.LauncherStatus
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import io.github.diamondrubinny.scary.ui.ScaryRoot
import io.github.diamondrubinny.scary.ui.home.HomeViewModel
import io.github.diamondrubinny.scary.ui.home.DocumentKind
import io.github.diamondrubinny.scary.ui.home.Screen
import io.github.diamondrubinny.scary.core.catalog.TimeBudget
import io.github.diamondrubinny.scary.core.model.MediaKind

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels {
        HomeViewModel.factory((application as ScaryApplication).container)
    }

    private val ambient = AmbientPlayer()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleOverride.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val language = LanguageStore.read(this)
        ScaryFonts.useFor(language)
        viewModel.setLanguage(language)
        if (savedInstanceState == null) {
            if (CrashGuard.consumeCrashLoop(this)) viewModel.enterSafeMode() else viewModel.leaveSafeMode()
        }
        setContent { ScaryRoot(viewModel) }
        handleDebugIntent(intent)

        val settings = (application as ScaryApplication).container.settingsRepository
        lifecycleScope.launch {
            // Sound only while the launcher is visible; leaving for SCARY Web stops it.
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // A trailer playing with sound, or a film in the internal player, has the room to itself meanwhile.
                combine(settings.prefs.map { it.soundsEnabled }, viewModel.trailerAudible, viewModel.player) { sounds, trailer, film ->
                    sounds && !trailer && film == null
                }
                    .distinctUntilChanged()
                    .collect { enabled -> if (enabled) ambient.start() else ambient.stop() }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as ScaryApplication).container.phoneRemote.handler = remoteHandler
    }

    override fun onStop() {
        super.onStop()
        (application as ScaryApplication).container.updateManager.onLeft()
        ambient.stop()
        viewModel.onBackgrounded()
        val remote = (application as ScaryApplication).container.phoneRemote
        if (remote.handler === remoteHandler) remote.handler = null
    }

    /**
     * The phone remote's commands for SCARY's screen. Arrows, OK and Back go in as the TV remote's keys would, so they
     * move the focus exactly as it does; they reach only SCARY (an app cannot press keys in other apps).
     */
    private val remoteHandler = PhoneRemoteServer.Handler { request ->
        withContext(Dispatchers.Main.immediate) {
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@withContext PhoneRemoteServer.Reply("not_front")
            when (request.command) {
                Command.UP -> pressKey(KeyEvent.KEYCODE_DPAD_UP)
                Command.DOWN -> pressKey(KeyEvent.KEYCODE_DPAD_DOWN)
                Command.LEFT -> pressKey(KeyEvent.KEYCODE_DPAD_LEFT)
                Command.RIGHT -> pressKey(KeyEvent.KEYCODE_DPAD_RIGHT)
                Command.OK -> pressKey(KeyEvent.KEYCODE_DPAD_CENTER)
                Command.BACK -> if (!viewModel.closeTopDialog()) onBackPressedDispatcher.onBackPressed()
                Command.HOME -> viewModel.onHomePressed()
                Command.SEARCH -> return@withContext PhoneRemoteServer.Reply("ok", viewModel.remoteSearch(request.text))
                Command.OPEN -> if (!viewModel.remoteOpen(request.text)) return@withContext PhoneRemoteServer.Reply("not_found")
                Command.TMDB_KEY -> return@withContext PhoneRemoteServer.Reply(viewModel.remoteTmdbKey(request.text))
                Command.AI_KEY -> return@withContext PhoneRemoteServer.Reply(viewModel.remoteAiKey(request.text))
                else -> Unit
            }
            PhoneRemoteServer.Reply("ok")
        }
    }

    /**
     * A key press where the TV remote's keys land. With SCARY's accessibility service on (Android 13 and later) it
     * goes through the system, so it reaches a dialog's window too (the PIN, the TMDB key); otherwise it goes to
     * SCARY's own window, where Compose moves the focus or clicks.
     */
    private fun pressKey(keyCode: Int) {
        val key = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> HomeButtonService.Key.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> HomeButtonService.Key.DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> HomeButtonService.Key.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> HomeButtonService.Key.RIGHT
            else -> HomeButtonService.Key.OK
        }
        if (HomeButtonService.arrowsEverywhere && HomeButtonService.instance?.press(key) == true) return
        val now = SystemClock.uptimeMillis()
        window.superDispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        window.superDispatchKeyEvent(KeyEvent(now, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, keyCode, 0))
    }

    override fun onResume() {
        super.onResume()
        // Apps may have been installed or removed while another app was in front.
        viewModel.refreshApps()
        // Back from a movie in Stremio (or another app): it may count as watched.
        viewModel.onResumed()
        // A new version of SCARY, when one is due to be looked for; or carrying on after allowing installs.
        (application as ScaryApplication).container.updateManager.onResumed()
        viewModel.updateLauncherStatus(
            LauncherStatus(HomeRole.isDefaultHome(this), HomeRole.isHomeButtonServiceOn(this)),
        )
    }

    private val keyBacklog = KeyBacklog()

    /**
     * Arrow presses that waited behind a stall arrive all at once and would run the focus across the rows by
     * themselves: only the first of such a backlog is delivered (core KeyBacklog). Presses on time are untouched.
     */
    // Overriding Activity.dispatchKeyEvent is public API; lint flags androidx's own override of it (a known false alarm).
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode in ARROWS && event.action != KeyEvent.ACTION_MULTIPLE) {
            val deliver = keyBacklog.deliver(
                keyCode = event.keyCode,
                down = event.action == KeyEvent.ACTION_DOWN,
                repeatCount = event.repeatCount,
                madeAt = event.eventTime,
                now = SystemClock.uptimeMillis(),
                pressedAt = event.downTime,
            )
            if (!deliver) return true
        }
        // A key that reaches an element the screen has just taken away (home rows rebuilt while the viewer presses a
        // key) makes the toolkit throw. On the owner's TV that crashed SCARY, the TV's home screen, over and over
        // (build 561, 2 Dec 2026: IllegalStateException in dispatchKeyEvent). The key is dropped instead, the focus
        // goes back to the screen, and where it was thrown is kept for Settings › About › Diagnostics.
        return try {
            super.dispatchKeyEvent(event)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "A key could not be delivered: ${e.javaClass.simpleName}")
            HealthLog.recordCaught(this, e)
            window.decorView.requestFocus()
            true
        }
    }

    /**
     * The remote's search or microphone key, on remotes that deliver it to the app rather than to the TV's assistant:
     * dictation into the text field on screen (Ask SCARY, search), or search with dictation.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_SEARCH || keyCode == KeyEvent.KEYCODE_VOICE_ASSIST) {
            // Held down: one request, not one per repeat.
            if (event.repeatCount == 0) viewModel.voiceKey()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onSearchRequested(): Boolean {
        viewModel.voiceKey()
        return true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) viewModel.onHomePressed()
        handleDebugIntent(intent)
    }

    /**
     * Debug builds only: lets CI open a specific screen for automated screenshots, e.g.
     * `adb shell am start -n <pkg>/.MainActivity --es scary.debug.open search --es scary.debug.query fincher`.
     * Release builds are not debuggable, so this does nothing there.
     */
    private fun handleDebugIntent(intent: Intent?) {
        if (intent == null || applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        val target = intent.getStringExtra(DEBUG_OPEN) ?: return
        viewModel.onHomePressed()
        when {
            target == "search" -> {
                viewModel.setSearchQuery(intent.getStringExtra(DEBUG_QUERY).orEmpty())
                viewModel.openSearch()
            }
            target == "apps" -> viewModel.openAllApps()
            target == "ask" -> viewModel.openAsk()
            target == "settings" -> viewModel.openSettings()
            target == "pin" -> viewModel.startPinSetup()
            target == "home" -> viewModel.onHomePressed()
            target == "surprise" -> viewModel.surprise()
            target == "family" -> viewModel.toggleFamilyNight()
            target == "trailer-intro" -> viewModel.debugShowTrailerIntro()
            target == "stats" -> {
                viewModel.openSettings()
                // Only through settings: with a PIN set, settings asks for it first.
                if (viewModel.screen.value == Screen.Settings) viewModel.openStats()
            }
            target == "remote" -> {
                viewModel.openSettings()
                if (viewModel.screen.value == Screen.Settings) viewModel.openPhoneRemote()
            }
            // "How much time do you have?" with a budget chosen, e.g. "time:double".
            target.startsWith("time:") -> TimeBudget.fromKey(target.removePrefix("time:"))?.let { budget ->
                viewModel.toggleTimeBudget(budget)
                viewModel.debugShowRow("time", focusKey = "time:chip:${budget.key}")
            }
            target == "trailers:off" || target == "trailers:on" -> viewModel.debugSetTrailers(target == "trailers:on")
            // Films or series: "tab:series", "tab:movie".
            target.startsWith("tab:") -> MediaKind.entries.firstOrNull { it.name.equals(target.removePrefix("tab:"), ignoreCase = true) }
                ?.let(viewModel::selectTab)
            // The bucket list: three films in it ("bucket:fill"), its screen, picking mode, and the question on return.
            target == "bucket:fill" -> viewModel.debugFillBucket()
            target == "bucket" -> viewModel.openBucket()
            target == "bucket:picking" -> viewModel.startPicking()
            target == "bucket:prompt" -> viewModel.debugBucketPrompt()
            // A home row brought into view, e.g. "row:moods" or "row:season:halloween"; with "mood:<key>", that mood
            // is chosen and its chip focused.
            target.startsWith("row:") -> viewModel.debugShowRow(target.removePrefix("row:"), focusKey = null)
            target.startsWith("mood:") -> Mood.fromKey(target.removePrefix("mood:"))?.let { mood ->
                viewModel.toggleMood(mood)
                viewModel.debugShowRow("moods", focusKey = "moods:chip:${mood.key}")
            }
            target == "privacy" || target == "accessibility" -> {
                viewModel.openSettings()
                viewModel.openDocument(if (target == "privacy") DocumentKind.Privacy else DocumentKind.Accessibility)
            }
            target.startsWith("language:") -> {
                // Consume the target first, or the recreated activity would read it again and loop.
                intent.removeExtra(DEBUG_OPEN)
                this.intent?.removeExtra(DEBUG_OPEN)
                LanguageStore.write(this, Language.fromCode(target.removePrefix("language:")))
                recreate()
            }
            target == "tmdb" -> {
                viewModel.openSettings()
                viewModel.openTmdbDialog()
            }
            target.startsWith("details:") -> viewModel.openDetails(target.removePrefix("details:"))
            // A real uncaught crash, so CI can check that three in a row start SCARY in safe mode.
            target == "crash" -> throw IllegalStateException("Debug crash")
        }
    }

    private companion object {
        const val TAG = "MainActivity"
        const val DEBUG_OPEN = "scary.debug.open"
        const val DEBUG_QUERY = "scary.debug.query"
        val ARROWS = setOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT)
    }
}
