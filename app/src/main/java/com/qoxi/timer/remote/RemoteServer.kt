// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer.remote

import fi.iki.elonen.NanoHTTPD
import java.io.IOException

/**
 * The moderator's remote control: serves the page and a small JSON API on the local network.
 *
 * - `GET /`: the page.
 * - `GET /api/state`: the timer, as [RemoteState.toJson].
 * - `POST /api/start`, `/api/pause`, `/api/reset`, `/api/sound?enabled=true|false`:
 *   commands, each answered with the new state.
 * - On the setup screen only: `POST /api/settings?talkMinutes=&warningMinutes=&alertMinutes=`
 *   (any of them), `/api/test-sound`, and `/api/load` (the tablet's SET).
 * - On the timer screen before it has started only: `POST /api/setup` ("Change time").
 *
 * A command that doesn't fit the tablet's current screen is answered 409 Conflict, so the
 * remote follows the same rules as the tablet's own buttons.
 *
 * Requests arrive on NanoHTTPD's threads; [controller] must accept calls from any thread.
 * Uses no Android APIs, so it can be tested on the JVM.
 */
class RemoteServer(
    private val controller: RemoteController,
    private val page: () -> ByteArray,
    port: Int,
) : NanoHTTPD(port) {

    override fun serve(session: IHTTPSession): Response = try {
        route(session)
    } catch (e: Exception) {
        text(Response.Status.INTERNAL_ERROR, e.message ?: "Error")
    }

    private fun route(session: IHTTPSession): Response {
        val method = session.method
        val path = session.uri
        if (method == Method.POST) {
            // Read any body so it can't be mistaken for the next request on the connection.
            session.parseBody(HashMap())
        }
        return when {
            method == Method.GET && (path == "/" || path == "/index.html") -> {
                val bytes = page()
                newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", bytes.inputStream(), bytes.size.toLong())
                    .noCache()
            }
            method == Method.GET && path == "/api/state" -> state()
            method == Method.POST && path == "/api/start" -> command { controller.start() }
            method == Method.POST && path == "/api/pause" -> command { controller.pause() }
            method == Method.POST && path == "/api/reset" -> command { controller.reset() }
            method == Method.POST && path == "/api/sound" ->
                when (session.parameters["enabled"]?.firstOrNull()) {
                    "true" -> command { controller.setSound(true) }
                    "false" -> command { controller.setSound(false) }
                    else -> text(Response.Status.BAD_REQUEST, "Expected enabled=true or enabled=false")
                }
            method == Method.POST && path == "/api/settings" -> onSetup { settings(session) }
            method == Method.POST && path == "/api/test-sound" -> onSetup { command { controller.testSound() } }
            method == Method.POST && path == "/api/load" -> onSetup { command { controller.loadTimer() } }
            method == Method.POST && path == "/api/setup" -> {
                val state = controller.state()
                if (state.onTimerScreen && state.atStart) {
                    command { controller.backToSetup() }
                } else {
                    text(Response.Status.CONFLICT, "Only before the timer has started")
                }
            }
            path.startsWith("/api/") && method != Method.GET && method != Method.POST ->
                text(Response.Status.METHOD_NOT_ALLOWED, "Method not allowed")
            else -> text(Response.Status.NOT_FOUND, "Not found")
        }
    }

    private inline fun onSetup(action: () -> Response): Response =
        if (controller.state().onTimerScreen) {
            text(Response.Status.CONFLICT, "Only on the setup screen")
        } else {
            action()
        }

    /** Applies whichever settings are given; all must be whole numbers. */
    private fun settings(session: IHTTPSession): Response {
        val given = SETTINGS.mapNotNull { name -> session.parameters[name]?.firstOrNull()?.let { name to it } }
        if (given.isEmpty()) return text(Response.Status.BAD_REQUEST, "Expected ${SETTINGS.joinToString()}")
        val values = given.map { (name, raw) ->
            name to (raw.toIntOrNull() ?: return text(Response.Status.BAD_REQUEST, "$name must be a whole number"))
        }
        // In this order, so a warning is checked against the new talk length.
        for ((name, value) in values) {
            when (name) {
                "talkMinutes" -> controller.setTalkMinutes(value)
                "warningMinutes" -> controller.setWarningMinutes(value)
                "alertMinutes" -> controller.setAlertMinutes(value)
            }
        }
        return state()
    }

    private inline fun command(action: () -> Unit): Response {
        action()
        return state()
    }

    private fun state(): Response =
        newFixedLengthResponse(Response.Status.OK, "application/json", controller.state().toJson()).noCache()

    private fun text(status: Response.Status, message: String): Response =
        newFixedLengthResponse(status, MIME_PLAINTEXT, message)

    private fun Response.noCache(): Response = apply { addHeader("Cache-Control", "no-store") }

    companion object {
        private val SETTINGS = listOf("talkMinutes", "warningMinutes", "alertMinutes")

        const val FIRST_PORT = 8080
        const val LAST_PORT = 8089

        /** Starts on the first free port from 8080 to 8089; null if none is free. Blocks briefly. */
        fun startOnFreePort(controller: RemoteController, page: () -> ByteArray): RemoteServer? {
            for (port in FIRST_PORT..LAST_PORT) {
                val server = RemoteServer(controller, page, port)
                try {
                    server.start(SOCKET_READ_TIMEOUT, true)
                    return server
                } catch (_: IOException) {
                    // Port taken: try the next one.
                }
            }
            return null
        }
    }
}
