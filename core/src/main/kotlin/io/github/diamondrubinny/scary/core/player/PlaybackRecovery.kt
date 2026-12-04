// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.player

/**
 * What the player does when playback fails (docs/PLAYER_PRO_PLAN.md, section A). Before, every failure tried Real-Debrid's
 * converted stream once and then gave up: a second without network, or a link that expired an hour into a film, ended
 * the film, and for TorBox (no converted stream) at once.
 *
 * Now the kind of failure decides:
 * - the network ([Kind.NETWORK]: no connection, a timeout, a server error): play on from the same second after a pause
 *   that grows ([delayMs]), a few times;
 * - the link ([Kind.LINK]: the download server says it is not there any more, HTTP 401, 403, 404 or 410): ask the
 *   account for a fresh link to the same file, then play on from the same second;
 * - the file ([Kind.FORMAT]: the TV cannot decode it or read its container): the converted stream, once, as before;
 * - anything else: said, with "Try again".
 *
 * Attempts are counted per run of trouble: after [CALM_MS] of playing well, the count starts again, so a film with a
 * bad evening of network still plays to its end, while a link that never works stops after [MAX_ATTEMPTS].
 */
object PlaybackRecovery {
    enum class Kind { NETWORK, LINK, FORMAT, OTHER }

    sealed interface Action {
        /** Wait [delayMs], then load the same link again from where the film was. */
        data class Retry(val delayMs: Long, val attempt: Int) : Action

        /** Ask the account for a new link to the same file, then play from where the film was. */
        data class FreshLink(val attempt: Int) : Action

        /** Real-Debrid's converted stream (the TV cannot play the file as it is). */
        data object Converted : Action

        /** Nothing more to try by itself: say why, and offer "Try again". */
        data class GiveUp(val reason: Reason) : Action
    }

    /** Why the player stopped, for the message (by kind only: never an address or a file name). */
    enum class Reason { NETWORK, LINK, FORMAT, OTHER }

    const val MAX_ATTEMPTS = 5
    const val CALM_MS = 60_000L
    private val DELAYS_MS = longArrayOf(1_000, 2_000, 4_000, 8_000, 15_000)

    /** Media3's PlaybackException error codes, grouped as its documentation groups them (1xxx misc, 2xxx IO, 3xxx parsing, 4xxx decoding, 5xxx audio track). */
    fun kindOf(errorCode: Int, httpStatus: Int?): Kind = when {
        httpStatus != null && httpStatus in LINK_STATUSES -> Kind.LINK
        errorCode == ERROR_FILE_NOT_FOUND -> Kind.LINK
        errorCode in 2000..2999 -> Kind.NETWORK
        errorCode == ERROR_TIMEOUT -> Kind.NETWORK
        // A container that reads as broken may be one cut short by the network: tried again once first (OTHER).
        errorCode == ERROR_CONTAINER_UNSUPPORTED -> Kind.FORMAT
        errorCode in 4000..4999 -> Kind.FORMAT
        errorCode in 5000..5999 -> Kind.FORMAT
        else -> Kind.OTHER
    }

    /**
     * The next step for a failure of [kind]. [attempts] is how many recoveries were tried in this run of trouble;
     * [canConvert] whether a converted stream is still to try; [canRefresh] whether the account can give a fresh link.
     */
    fun next(kind: Kind, attempts: Int, canConvert: Boolean, canRefresh: Boolean): Action {
        val attempt = attempts + 1
        return when (kind) {
            Kind.FORMAT -> if (canConvert) Action.Converted else Action.GiveUp(Reason.FORMAT)
            Kind.LINK -> when {
                attempt > MAX_ATTEMPTS -> Action.GiveUp(Reason.LINK)
                canRefresh -> Action.FreshLink(attempt)
                // No way to a new link: the same one may still answer after a pause (a server that blinked).
                attempt <= 2 -> Action.Retry(delayMs(attempt), attempt)
                else -> Action.GiveUp(Reason.LINK)
            }
            Kind.NETWORK -> when {
                attempt > MAX_ATTEMPTS -> Action.GiveUp(Reason.NETWORK)
                // Half way through, the link itself may be what fails (some servers answer an expired link with a dropped connection).
                attempt == 3 && canRefresh -> Action.FreshLink(attempt)
                else -> Action.Retry(delayMs(attempt), attempt)
            }
            Kind.OTHER -> if (attempt <= 1) Action.Retry(delayMs(attempt), attempt) else if (canConvert) Action.Converted else Action.GiveUp(Reason.OTHER)
        }
    }

    /** The pause before attempt [attempt] (1-based): 1, 2, 4, 8, then 15 seconds. */
    fun delayMs(attempt: Int): Long = DELAYS_MS[(attempt - 1).coerceIn(0, DELAYS_MS.size - 1)]

    /** The attempts count after playing well for [playingWellMs]: back to 0 once calm long enough. */
    fun attemptsAfterCalm(attempts: Int, playingWellMs: Long): Int = if (playingWellMs >= CALM_MS) 0 else attempts

    private val LINK_STATUSES = setOf(401, 403, 404, 410)

    // Media3 PlaybackException codes (androidx.media3.common.PlaybackException), kept here so core needs no Media3.
    const val ERROR_TIMEOUT = 1003
    const val ERROR_FILE_NOT_FOUND = 2005
    const val ERROR_CONTAINER_MALFORMED = 3001
    const val ERROR_CONTAINER_UNSUPPORTED = 3003
}
