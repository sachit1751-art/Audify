// Copyright (c) 2026 Sachit. All rights reserved.
// Project: AUDIFY
package com.music.audify.data.presence

import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PresenceTest {
    private lateinit var server: MockWebServer
    private val id = "3f2b8c1e-9a4d-4e6f-8b7a-1c2d3e4f5a6b"

    @BeforeTest
    fun start() {
        server = MockWebServer()
        repeat(10) { server.enqueue(MockResponse().setBody("""{"intervalSec":300}""")) }
        server.start()
    }

    @AfterTest
    fun stop() = server.shutdown()

    private fun nextPing(timeoutMs: Long = 1_000): JsonObject? {
        val request = server.takeRequest(timeoutMs, TimeUnit.MILLISECONDS) ?: return null
        assertEquals("POST", request.method)
        assertEquals("/api/presence", request.path)
        assertNull(request.getHeader("Origin"))
        return Json.parseToJsonElement(request.body.readUtf8()).jsonObject
    }

    private fun JsonObject.isOpen() = getValue("open").jsonPrimitive.boolean

    @Test
    fun opensThenClosesAfterTheDebounce() = runTest {
        val presence = Presence(PresencePlatform.Pc, id, server.url("/api/presence").toString(), backgroundScope)
        presence.setOpen(true)
        runCurrent()
        val open = nextPing()!!
        assertEquals(id, open.getValue("id").jsonPrimitive.content)
        assertEquals("pc", open.getValue("platform").jsonPrimitive.content)
        assertEquals(true, open.isOpen())

        presence.setOpen(false)
        runCurrent()
        advanceTimeBy(1_999)
        assertNull(nextPing(timeoutMs = 50), "close should wait out the debounce")
        advanceTimeBy(1)
        runCurrent()
        assertEquals(false, nextPing()!!.isOpen())
    }

    @Test
    fun aQuickReopenCancelsThePendingClose() = runTest {
        val presence = Presence(PresencePlatform.Android, id, server.url("/api/presence").toString(), backgroundScope)
        presence.setOpen(true)
        runCurrent()
        assertEquals("android", nextPing()!!.getValue("platform").jsonPrimitive.content)

        presence.setOpen(false)
        runCurrent()
        advanceTimeBy(1_999)
        presence.setOpen(true)
        runCurrent()
        assertEquals(true, nextPing()!!.isOpen())
        advanceTimeBy(2_001)
        runCurrent()
        assertNull(nextPing(timeoutMs = 50), "the superseded close must never be sent")
    }

    @Test
    fun neverOpenedSendsNothing() = runTest {
        val presence = Presence(PresencePlatform.Pc, id, server.url("/api/presence").toString(), backgroundScope)
        presence.setOpen(false)
        runCurrent()
        assertNull(nextPing(timeoutMs = 50))
    }

    @Test
    fun closeBlockingSendsBeforeReturning() = runTest {
        val presence = Presence(PresencePlatform.Pc, id, server.url("/api/presence").toString(), backgroundScope)
        presence.setOpen(true)
        runCurrent()
        assertEquals(true, nextPing()!!.isOpen())
        presence.closeBlocking()
        assertEquals(false, nextPing(timeoutMs = 50)!!.isOpen())
    }
}
