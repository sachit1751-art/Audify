package com.music.audify.data

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

class AccountScopedCatalogCacheTest {
    private val root = Files.createTempDirectory("audify-catalog-cache-test").toFile()
    private var now = 10_000L
    private val cache = AccountScopedCatalogCache(root) { now }

    @After
    fun cleanup() {
        root.deleteRecursively()
    }

    @Test
    fun persistsAcrossInstancesAndKeepsAccountsIsolated() {
        val payload = buildJsonObject { put("title", "Account A playlist") }
        assertTrue(cache.write("account-a:profile-1", "library", payload))

        val restarted = AccountScopedCatalogCache(root) { now }
        assertEquals("Account A playlist", restarted.read("account-a:profile-1", "library", 60_000)
            ?.payload?.get("title")?.jsonPrimitive?.content)
        assertNull(restarted.read("account-b:profile-1", "library", 60_000))
        assertNull(restarted.read("account-a:profile-2", "library", 60_000))
    }

    @Test
    fun replacesAnExistingEntryWithoutLeavingPartialJson() {
        assertTrue(cache.write("account", "home", buildJsonObject { put("revision", 1) }))
        now += 1_000
        assertTrue(cache.write("account", "home", buildJsonObject { put("revision", 2) }))
        assertEquals("2", cache.read("account", "home", 60_000)
            ?.payload?.get("revision")?.jsonPrimitive?.content)
        assertEquals(1, root.listFiles().orEmpty().count { it.extension == "json" })
        assertTrue(root.listFiles().orEmpty().none { it.name.endsWith(".tmp") })
    }

    @Test
    fun reportsStaleEntriesWithoutDiscardingThem() {
        assertTrue(cache.write("account", "home", buildJsonObject { put("count", 4) }))
        now += 20_000
        val stale = cache.read("account", "home", maxAgeMillis = 5_000)
        assertNotNull(stale)
        assertFalse(stale!!.isFresh)
        assertEquals(4, stale.payload["count"]?.jsonPrimitive?.content?.toInt())
    }

    @Test
    fun removesEntriesBeyondTheMaximumStaleWindow() {
        cache.write("account", "home", buildJsonObject { put("count", 1) })
        now += 31L * 24 * 60 * 60 * 1_000
        assertNull(cache.read("account", "home", maxAgeMillis = 1_000))
        assertTrue(root.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun invalidationIsScopedToAccountAndNamespace() {
        val payload = buildJsonObject { put("ok", true) }
        cache.write("account-a", "home", payload)
        cache.write("account-a", "library", payload)
        cache.write("account-b", "home", payload)

        assertTrue(cache.invalidate("account-a", "home"))
        assertNull(cache.read("account-a", "home", 100_000))
        assertNotNull(cache.read("account-a", "library", 100_000))
        assertNotNull(cache.read("account-b", "home", 100_000))
        assertEquals(1, cache.invalidateAccount("account-a"))
        assertNotNull(cache.read("account-b", "home", 100_000))
    }

    @Test
    fun corruptEntriesAreDiscardedAndDoNotBreakReads() {
        cache.write("account", "home", buildJsonObject { put("ok", true) })
        val file = root.listFiles()!!.single()
        file.writeText("{not valid json")
        assertNull(cache.read("account", "home", 100_000))
        assertFalse(file.exists())
    }

    @Test
    fun concurrentWritesRemainReadable() {
        val workers = 6
        val executor = Executors.newFixedThreadPool(workers)
        val gate = CountDownLatch(1)
        val done = CountDownLatch(workers)
        repeat(workers) { index ->
            executor.execute {
                gate.await()
                cache.write("account", "namespace-$index", buildJsonObject { put("value", index) })
                done.countDown()
            }
        }
        gate.countDown()
        done.await()
        executor.shutdown()
        repeat(workers) { index ->
            assertEquals(index.toString(), cache.read("account", "namespace-$index", 100_000)
                ?.payload?.get("value")?.jsonPrimitive?.content)
        }
    }
}
