// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer.remote

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class RemoteServerTest {
    /** A timer that only records commands. */
    private class FakeController : RemoteController {
        var state = RemoteState(true, 60_000, 30_000, false, true, false, 120_000)
        val calls = mutableListOf<String>()
        override fun state() = state
        override fun start() { calls += "start"; state = state.copy(running = true, atStart = false) }
        override fun pause() { calls += "pause"; state = state.copy(running = false) }
        override fun reset() { calls += "reset"; state = state.copy(running = false, atStart = true) }
        override fun setSound(enabled: Boolean) { calls += "sound=$enabled"; state = state.copy(soundEnabled = enabled) }
        override fun setTalkMinutes(minutes: Int) { calls += "talk=$minutes"; state = state.copy(talkMinutes = minutes) }
        override fun setWarningMinutes(minutes: Int) { calls += "warning=$minutes"; state = state.copy(warningMinutes = minutes) }
        override fun setAlertMinutes(minutes: Int) { calls += "alert=$minutes"; state = state.copy(alertMs = minutes * 60_000L) }
        override fun testSound() { calls += "test" }
        override fun loadTimer() { calls += "load"; state = state.copy(onTimerScreen = true, atStart = true) }
        override fun backToSetup() { calls += "setup"; state = state.copy(onTimerScreen = false, atStart = false) }
    }

    private val controller = FakeController()
    private val page = "<!doctype html><title>remote</title>".toByteArray()
    private lateinit var server: RemoteServer

    @Before
    fun start() {
        // Port 0: any free port.
        server = RemoteServer(controller, { page }, 0).apply { start(5_000, true) }
    }

    @After
    fun stop() = server.stop()

    private class Reply(val code: Int, val type: String?, val body: String, val cacheControl: String?)

    private fun call(method: String, path: String): Reply {
        val connection = URL("http://127.0.0.1:${server.listeningPort}$path").openConnection() as HttpURLConnection
        connection.requestMethod = method
        if (method == "POST") {
            connection.doOutput = true
            connection.outputStream.close()
        }
        val code = connection.responseCode
        val stream = if (code < 400) connection.inputStream else connection.errorStream
        val body = stream?.use { it.readBytes().decodeToString() }.orEmpty()
        return Reply(code, connection.contentType, body, connection.getHeaderField("Cache-Control"))
            .also { connection.disconnect() }
    }

    @Test
    fun servesThePage() {
        val reply = call("GET", "/")
        assertEquals(200, reply.code)
        assertTrue(reply.type!!.startsWith("text/html"))
        assertEquals(page.decodeToString(), reply.body)
    }

    @Test
    fun servesTheState() {
        val reply = call("GET", "/api/state")
        assertEquals(200, reply.code)
        assertEquals("application/json", reply.type)
        assertEquals("no-store", reply.cacheControl)
        assertEquals(controller.state.toJson(), reply.body)
    }

    @Test
    fun commandsReachTheTimerAndAnswerWithTheNewState() {
        assertEquals(controller.state.copy(running = true, atStart = false).toJson(), call("POST", "/api/start").body)
        assertEquals(controller.state.copy(running = false).toJson(), call("POST", "/api/pause").body)
        assertEquals(200, call("POST", "/api/reset").code)
        assertTrue(call("POST", "/api/sound?enabled=true").body.contains("\"soundEnabled\":true"))
        assertTrue(call("POST", "/api/sound?enabled=false").body.contains("\"soundEnabled\":false"))
        assertEquals(listOf("start", "pause", "reset", "sound=true", "sound=false"), controller.calls)
    }

    @Test
    fun setupScreenSettingsAndSet() {
        controller.state = controller.state.copy(onTimerScreen = false, atStart = false)
        val reply = call("POST", "/api/settings?talkMinutes=40&warningMinutes=5")
        assertEquals(200, reply.code)
        assertTrue(reply.body.contains("\"talkMinutes\":40,\"warningMinutes\":5"))
        assertEquals(200, call("POST", "/api/settings?alertMinutes=3").code)
        assertEquals(200, call("POST", "/api/test-sound").code)
        assertEquals(200, call("POST", "/api/load").code)
        // Loaded and not started: "Change time" goes back.
        assertEquals(200, call("POST", "/api/setup").code)
        assertEquals(listOf("talk=40", "warning=5", "alert=3", "test", "load", "setup"), controller.calls)
    }

    @Test
    fun settingsFollowTheTabletsScreen() {
        // The fake starts on the timer screen, not started.
        assertEquals(409, call("POST", "/api/settings?talkMinutes=40").code)
        assertEquals(409, call("POST", "/api/load").code)
        assertEquals(409, call("POST", "/api/test-sound").code)
        // Once started, no going back to setup.
        call("POST", "/api/start")
        assertEquals(409, call("POST", "/api/setup").code)
        assertEquals(listOf("start"), controller.calls)
    }

    @Test
    fun rejectsBadSettings() {
        controller.state = controller.state.copy(onTimerScreen = false)
        assertEquals(400, call("POST", "/api/settings").code)
        assertEquals(400, call("POST", "/api/settings?talkMinutes=ten").code)
        // Nothing is applied when any value is bad.
        assertEquals(400, call("POST", "/api/settings?talkMinutes=30&warningMinutes=x").code)
        assertEquals(emptyList<String>(), controller.calls)
    }

    @Test
    fun rejectsWhatItDoesNotKnow() {
        assertEquals(400, call("POST", "/api/sound").code)
        assertEquals(400, call("POST", "/api/sound?enabled=maybe").code)
        assertEquals(404, call("GET", "/nothing").code)
        // Commands only by POST, so a link or a prefetch can't change the timer.
        assertEquals(404, call("GET", "/api/start").code)
        assertEquals(emptyList<String>(), controller.calls)
    }
}
