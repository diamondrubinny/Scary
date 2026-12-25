// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.stability

import android.content.Context
import android.os.Process
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.edit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * What went wrong lately, for Settings → About → Diagnostics, so a viewer can show it (a photo of the screen) when
 * SCARY crashes, freezes or shows no online films. Only where in SCARY's code it happened (class, method, line) and
 * when: never an error's message, a URL, a film or anything about the viewer. Kept on this TV only (not backed up),
 * never sent anywhere.
 */
object HealthLog {
    private const val FILE = "health_log"
    private const val CRASH = "last_crash"
    private const val FREEZE = "last_freeze"
    private const val FREEZES = "freezes"
    private const val ONLINE = "online"
    private const val REFRESH = "refresh"
    private const val QUALITY = "quality"
    private const val FILM_QUALITY = "film_quality"
    private const val STARTS = "starts"
    private const val DRAWING = "drawing"
    private const val MAX_STARTS = 5
    private const val OWN_PACKAGE = "io.github.diamondrubinny.scary"
    private const val FRAMES = 4

    data class Report(
        val crash: String?,
        val freeze: String?,
        val freezes: Int,
        val online: String?,
        /** "15.11 10:30 · 28/30 · 70/70": pages of the online rows, then of the categories, loaded of those asked for. */
        val refresh: String? = null,
        /** "16.11 21:10 · 41 · 3": American films kept out of the rows about a place, and those waiting for a language. */
        val quality: String? = null,
        /**
         * "19.11 21:10 · 0 · 9 · 20 · 7 · 12": films the last refresh kept out of the online rows for being incomplete,
         * too short, unrated, rated low, or without fear (core FilmQuality.Problem, in that order).
         */
        val filmQuality: String? = null,
        /**
         * "16.11 21:10 · 3.2 s · 3.0 s / 5 · 0.6 + 0.2 + 0.4 + 1.2 + 0.3 + 0.5": how long SCARY took, from opening, to
         * show its first rows (the last start, then the average of the last ones), and where the last start's time
         * went (see [mark]): before SCARY's own code, the settings, the saved keys, the library, the rows, drawing.
         */
        val startup: String? = null,
        /** "02.12 15:49 · 250 ms": the moving background was held still, and how long this TV took per frame. */
        val drawing: String? = null,
        /**
         * "4 · 1 · 0", counted since SCARY was opened and kept nowhere: Left or Right presses stopped at the end of a
         * home row, then how often the focus was lost on the home screen and put back on a card, or on the top film.
         * A focus seen jumping between rows with all three at zero has another cause than these.
         */
        val focus: String? = null,
    )

    fun read(context: Context): Report {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return Report(
            prefs.getString(CRASH, null),
            prefs.getString(FREEZE, null),
            prefs.getInt(FREEZES, 0),
            prefs.getString(ONLINE, null),
            prefs.getString(REFRESH, null),
            prefs.getString(QUALITY, null),
            prefs.getString(FILM_QUALITY, null),
            startupLine(prefs.getString(STARTS, null)),
            prefs.getString(DRAWING, null),
            focusCounts.joinToString(" · ") { it.get().toString() },
        )
    }

    /** See [Report.focus]: one count for each of [FOCUS_ROW_END], [FOCUS_BACK_TO_CARD] and [FOCUS_BACK_TO_TOP]. */
    private val focusCounts = List(3) { java.util.concurrent.atomic.AtomicInteger(0) }
    const val FOCUS_ROW_END = 0
    const val FOCUS_BACK_TO_CARD = 1
    const val FOCUS_BACK_TO_TOP = 2

    /** One more of [what] happened to the focus on the home screen. Only a count, in memory. */
    fun countFocus(what: Int) {
        focusCounts.getOrNull(what)?.incrementAndGet()
    }

    fun clear(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { clear() }

    /** From the crash handler: the process is about to die, so written at once. */
    fun recordCrash(context: Context, error: Throwable) {
        val root = generateSequence(error) { it.cause.takeIf { cause -> cause !== it } }.take(5).last()
        val line = "${stamp()} · ${root.javaClass.simpleName} ${where(root.stackTrace)}"
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit(commit = true) { putString(CRASH, line) }
    }

    /**
     * A failure SCARY caught and lived through (a key the toolkit could not deliver, 2 Dec 2026), shown as the last
     * crash with "caught": where it was thrown, in the toolkit's own frames too, since SCARY's frame alone said only
     * that it came from a key press.
     */
    fun recordCaught(context: Context, error: Throwable) {
        val line = "${stamp()} · caught ${error.javaClass.simpleName} ${where(error.stackTrace, ownOnly = false)}"
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putString(CRASH, line) }
    }

    /** The moving background was held still on this TV: frames took [medianMs] each (core FramePace). */
    fun recordSlowDrawing(context: Context, medianMs: Long) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putString(DRAWING, "${stamp()} · $medianMs ms") }
    }

    /** The online catalog's last answer: "OK" or the kind of failure (an HTTP code, a network error's type). */
    fun recordOnline(context: Context, ok: Boolean, problem: String?) {
        val line = if (ok) "${stamp()} · OK" else "${stamp()} · ${problem ?: "failed"}"
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putString(ONLINE, line) }
    }

    /** The last refresh of the online rows: how many of their pages loaded, and of the categories' pool (once filled). */
    fun recordRefresh(context: Context, rowsLoaded: Int, rowsTotal: Int, categoriesLoaded: Int?, categoriesTotal: Int?) {
        val categories = if (categoriesLoaded != null && categoriesTotal != null) " · $categoriesLoaded/$categoriesTotal" else ""
        val line = "${stamp()} · $rowsLoaded/$rowsTotal$categories"
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putString(REFRESH, line) }
    }

    /** The origin check of the last refresh (core RowAudit.held): counts only, never a film's name. */
    fun recordQuality(context: Context, keptOut: Int, unclear: Int) {
        val line = "${stamp()} · $keptOut · $unclear"
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putString(QUALITY, line) }
    }

    /** The check on the films themselves (core FilmQuality): how many each rule left out, in the rules' order. Counts only. */
    fun recordFilmQuality(context: Context, counts: List<Int>) {
        val line = stamp() + counts.joinToString("") { " · $it" }
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putString(FILM_QUALITY, line) }
    }

    private val firstRowsRecorded = java.util.concurrent.atomic.AtomicBoolean(false)

    /** The moments of this start that [mark] was told of, each in milliseconds since the process began. */
    private val startMarks = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /**
     * SCARY's own code began; the settings were read; the saved keys were read; the library was read; the home rows
     * were made of it. In this order.
     */
    const val MARK_APP = "app"
    const val MARK_SETTINGS = "settings"
    const val MARK_KEYS = "keys"
    const val MARK_LIBRARY = "library"
    const val MARK_ROWS = "rows"
    private val MARKS = listOf(MARK_APP, MARK_SETTINGS, MARK_KEYS, MARK_LIBRARY, MARK_ROWS)

    /**
     * A moment of this start, kept the first time only: a slow start (13.9 s to the first rows on a TV, 25 Dec 2026)
     * says nothing of where the seconds went without these. Only durations, shown in Diagnostics with the start.
     */
    fun mark(name: String) {
        startMarks.putIfAbsent(name, SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime())
    }

    /**
     * Called when the home screen has drawn its first rows: how long since this process started, once per start. The
     * last [MAX_STARTS] are kept so a slow start can be told from one slow morning. Only a time and durations: the
     * whole start, and how long each of its parts took ([mark]).
     */
    fun recordFirstRows(context: Context) {
        if (!firstRowsRecorded.compareAndSet(false, true)) return
        val millis = SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()
        if (millis !in 1..MAX_START_MS) return
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val marks = MARKS.joinToString(",") { (startMarks[it] ?: -1L).toString() }
        val kept = (prefs.getString(STARTS, null)?.split(';').orEmpty().filter { it.isNotBlank() } + "${stamp()}|$millis|$marks").takeLast(MAX_STARTS)
        prefs.edit { putString(STARTS, kept.joinToString(";")) }
    }

    private const val MAX_START_MS = 10 * 60_000L

    /** "16.11 21:10 · 3.2 s · 3.0 s / 5 · 0.6 + 0.2 + 0.4 + 1.2 + 0.3 + 0.5" from the stored starts; null when there are none. */
    private fun startupLine(stored: String?): String? {
        val starts = stored?.split(';').orEmpty().mapNotNull { entry ->
            val parts = entry.split('|')
            val millis = parts.getOrNull(1)?.toLongOrNull()?.takeIf { it in 1..MAX_START_MS } ?: return@mapNotNull null
            Triple(parts[0], millis, parts.getOrNull(2))
        }
        val last = starts.lastOrNull() ?: return null
        fun seconds(ms: Long) = String.format(Locale.ROOT, "%.1f s", ms / 1000.0)
        val average = starts.sumOf { it.second } / starts.size
        val went = startParts(last.second, last.third)?.let { " · $it" }.orEmpty()
        return "${last.first} · ${seconds(last.second)} · ${seconds(average)} / ${starts.size}$went"
    }

    /**
     * "0.6 + 0.2 + 0.4 + 1.2 + 0.3 + 0.5": the seconds of a start of [total] ms between its marks ([stored],
     * "a,b,c,d,e" in [MARKS]' order), and from the last of them to the first rows. Null for a start kept before marks
     * were, or one whose marks are not all there and in order. On a TV that asks who is watching, the last part
     * holds the time the viewer took to answer. Each part is rounded on its own, so they can miss the whole by 0.1.
     */
    private fun startParts(total: Long, stored: String?): String? {
        val marks = stored?.split(',')?.mapNotNull { it.toLongOrNull() } ?: return null
        if (marks.size != MARKS.size) return null
        val moments = listOf(0L) + marks + total
        if (moments.zipWithNext().any { (before, after) -> after < before }) return null
        return moments.zipWithNext().joinToString(" + ") { (before, after) -> String.format(Locale.ROOT, "%.1f", (after - before) / 1000.0) }
    }

    private fun recordFreeze(context: Context, seconds: Float, frames: Array<StackTraceElement>) {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val line = "${stamp()} · ${String.format(Locale.ROOT, "%.1f", seconds)} s ${where(frames)}"
        prefs.edit {
            putString(FREEZE, line)
            putInt(FREEZES, prefs.getInt(FREEZES, 0) + 1)
        }
    }

    /** "at HomeViewModel.kt:512 (buildState) ← …": SCARY's own frames first, else the top of the stack. */
    private fun where(frames: Array<StackTraceElement>, ownOnly: Boolean = true): String {
        val own = if (ownOnly) frames.filter { it.className.startsWith(OWN_PACKAGE) } else emptyList()
        val shown = (own.ifEmpty { frames.toList() }).take(FRAMES)
        // In the release build R8 names every frame's file "r8-map-id-<the build's mapping id>", the same for all: the
        // id is said once, and each frame is told by its (obfuscated) class instead, which the build's mapping turns
        // back into the real class, method and line (build 606, 4 Dec 2026: four frames that all read "r8-map-id-…").
        val mapId = shown.firstNotNullOfOrNull { it.fileName?.takeIf { name -> name.startsWith(R8_FILE) } }?.removePrefix(R8_FILE)
        val prefix = if (mapId != null) "map ${mapId.take(MAP_ID_SHOWN)} at " else "at "
        return shown.joinToString(" ← ", prefix = prefix) { frame -> "${frameName(frame)}:${frame.lineNumber} (${frame.methodName})" }
    }

    /** The frame's file, or its class when the file says nothing of it (R8's mapping id, or none). */
    private fun frameName(frame: StackTraceElement): String {
        val file = frame.fileName
        return if (file == null || file.startsWith(R8_FILE)) frame.className else file
    }

    private const val R8_FILE = "r8-map-id-"
    private const val MAP_ID_SHOWN = 8

    private fun stamp(): String = SimpleDateFormat("dd.MM HH:mm", Locale.ROOT).format(Date())

    /**
     * Watches the main thread from a thread of its own: when it does not answer for [FREEZE_MS], where it is stuck is
     * written down once, with how long it lasted. A quiet thread that wakes once a second; it changes nothing in the app.
     */
    fun startFreezeWatch(context: Context) {
        val appContext = context.applicationContext
        val main = Handler(Looper.getMainLooper())
        Thread({
            while (true) {
                val answered = AtomicBoolean(false)
                val asked = SystemClock.uptimeMillis()
                main.post { answered.set(true) }
                var frames: Array<StackTraceElement>? = null
                while (!answered.get()) {
                    try {
                        Thread.sleep(POLL_MS)
                    } catch (e: InterruptedException) {
                        return@Thread
                    }
                    // Where it is stuck, taken while it still is.
                    if (frames == null && SystemClock.uptimeMillis() - asked >= FREEZE_MS) frames = Looper.getMainLooper().thread.stackTrace
                }
                frames?.let { recordFreeze(appContext, (SystemClock.uptimeMillis() - asked) / 1000f, it) }
                try {
                    Thread.sleep(PERIOD_MS)
                } catch (e: InterruptedException) {
                    return@Thread
                }
            }
        }, "scary-freeze-watch").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }.start()
    }

    private const val FREEZE_MS = 2_000L
    private const val POLL_MS = 250L
    private const val PERIOD_MS = 1_000L
}
