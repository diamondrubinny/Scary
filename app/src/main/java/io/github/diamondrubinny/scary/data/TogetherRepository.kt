// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.data

import android.util.Log
import io.github.diamondrubinny.scary.core.together.Together
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Brother night's connection to the relay (docs/BROTHER_NIGHT_PLAN.md, tools/sync-server): one room at a time, made
 * here ([host]) or joined by its code ([join]). What the other TV does arrives in [events]; the room itself in [state].
 * Nothing is kept on the TV: leaving the room, or SCARY closing, forgets it.
 *
 * Only HTTPS (wss) to the relay's address; with the VPN kill switch on and the tunnel down, nothing is sent ([blocked]).
 */
class TogetherRepository(private val relayUrl: String) {
    enum class Phase { IDLE, CONNECTING, WAITING, TOGETHER, CLOSED }

    /** Why the room could not be made or joined, or ended. */
    enum class Problem { UNREACHABLE, NO_ROOM, FULL, TOO_MANY, BAD_CODE, BLOCKED }

    data class State(
        val phase: Phase = Phase.IDLE,
        val code: String? = null,
        val film: Together.Film? = null,
        /** The other TVs in the room, by the names they gave. */
        val peers: List<String> = emptyList(),
        val hosting: Boolean = false,
        val problem: Problem? = null,
    ) {
        val active: Boolean get() = phase == Phase.CONNECTING || phase == Phase.WAITING || phase == Phase.TOGETHER
    }

    /** Something the other TV did, or a peer coming or going (for the player's messages). */
    sealed interface Event {
        data class Did(val from: String, val what: Together.Out) : Event
        data class Came(val name: String) : Event
        data class Left(val name: String) : Event
    }

    var blocked: () -> Boolean = { false }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        // The relay pings every 30 seconds; this keeps a quiet room open behind a home router too.
        .pingInterval(25, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 32, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    @Volatile private var socket: WebSocket? = null

    /** Makes a room for [film]; its code arrives in [state]. */
    fun host(name: String, film: Together.Film) = open(Together.Out.Create(cleanName(name), film), hosting = true, film = film)

    /** Joins the room [typed] names; false when it cannot be a code (nothing is sent then). */
    fun join(typed: String, name: String): Boolean {
        val code = Together.normalizeCode(typed)
        if (code == null) {
            _state.value = State(Phase.CLOSED, problem = Problem.BAD_CODE)
            return false
        }
        open(Together.Out.Join(code, cleanName(name)), hosting = false, film = null, code = code)
        return true
    }

    /** Tells the other TV what this one did. Nothing happens outside a room. */
    fun send(message: Together.Out) {
        if (_state.value.phase != Phase.WAITING && _state.value.phase != Phase.TOGETHER) return
        socket?.send(Together.encode(message))
    }

    fun leave() {
        socket?.let { open ->
            open.send(Together.encode(Together.Out.Leave))
            open.close(NORMAL_CLOSURE, null)
        }
        socket = null
        _state.value = State()
    }

    /** Forgets a closed room's problem, once the viewer read it. */
    fun clearProblem() {
        if (!_state.value.active) _state.value = State()
    }

    private fun cleanName(name: String): String = Together.cleanText(name, Together.MAX_NAME) ?: "SCARY"

    private fun open(first: Together.Out, hosting: Boolean, film: Together.Film?, code: String? = null) {
        leave()
        if (blocked()) {
            _state.value = State(Phase.CLOSED, problem = Problem.BLOCKED)
            return
        }
        if (!relayUrl.startsWith("wss://")) {
            _state.value = State(Phase.CLOSED, problem = Problem.UNREACHABLE)
            return
        }
        _state.value = State(Phase.CONNECTING, code = code, film = film, hosting = hosting)
        socket = client.newWebSocket(Request.Builder().url(relayUrl).build(), Listener(first))
    }

    private inner class Listener(private val first: Together.Out) : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            webSocket.send(Together.encode(first))
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (webSocket !== socket) return
            when (val message = Together.decode(text) ?: return) {
                is Together.In.Created -> _state.update { it.copy(phase = Phase.WAITING, code = message.code) }
                is Together.In.Joined -> _state.update { it.copy(phase = Phase.TOGETHER, film = message.film, peers = message.names) }
                is Together.In.PeerJoined -> {
                    _state.update { it.copy(phase = Phase.TOGETHER, peers = (it.peers + message.name).distinct()) }
                    _events.tryEmit(Event.Came(message.name))
                }
                is Together.In.PeerLeft -> {
                    _state.update { s -> s.copy(peers = s.peers - message.name, phase = if (s.hosting) Phase.WAITING else s.phase) }
                    _events.tryEmit(Event.Left(message.name))
                }
                is Together.In.Relayed -> _events.tryEmit(Event.Did(message.from, message.message))
                is Together.In.Failed -> when (message.error) {
                    Together.Error.NO_ROOM -> fail(webSocket, Problem.NO_ROOM)
                    Together.Error.FULL -> fail(webSocket, Problem.FULL)
                    Together.Error.TOO_MANY -> fail(webSocket, Problem.TOO_MANY)
                    // A message the relay did not take is dropped there; the room goes on.
                    Together.Error.BAD_MESSAGE, Together.Error.NOT_IN_ROOM -> Unit
                }
            }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (webSocket === socket) fail(webSocket, null)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            // Never the address in the log; only what kind of failure it was.
            Log.w(TAG, "Relay connection failed: ${t.javaClass.simpleName}")
            if (webSocket === socket) fail(webSocket, Problem.UNREACHABLE)
        }
    }

    private fun fail(webSocket: WebSocket, problem: Problem?) {
        webSocket.close(NORMAL_CLOSURE, null)
        socket = null
        _state.update { it.copy(phase = Phase.CLOSED, peers = emptyList(), problem = problem) }
    }

    private companion object {
        const val TAG = "ScaryTogether"
        const val NORMAL_CLOSURE = 1000
    }
}
