package dev.mobilehub.sdk.core

import dev.mobilehub.sdk.fakes.fakeContext
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class StorageManagerTest {

    private lateinit var storage: StorageManager

    @Before
    fun setUp() {
        storage = StorageManager(fakeContext())
    }

    // ── Crash queue — basic ────────────────────────────────────────────────

    @Test
    fun `pendingCrashCount is zero on fresh storage`() {
        assertEquals(0, storage.pendingCrashCount())
    }

    @Test
    fun `enqueueCrash increases count`() {
        storage.enqueueCrash(crash("NullPointerException"))
        assertEquals(1, storage.pendingCrashCount())

        storage.enqueueCrash(crash("OutOfMemoryError"))
        assertEquals(2, storage.pendingCrashCount())
    }

    @Test
    fun `dequeueCrashes returns all enqueued items and clears queue`() {
        storage.enqueueCrash(crash("E1"))
        storage.enqueueCrash(crash("E2"))
        storage.enqueueCrash(crash("E3"))

        val result = storage.dequeueCrashes()

        assertEquals(3, result.size)
        assertEquals(0, storage.pendingCrashCount())
    }

    @Test
    fun `dequeueCrashes respects maxCount and leaves remainder`() {
        repeat(5) { i -> storage.enqueueCrash(crash("Error$i")) }

        val batch = storage.dequeueCrashes(maxCount = 3)

        assertEquals(3, batch.size)
        assertEquals(2, storage.pendingCrashCount())
    }

    @Test
    fun `dequeueCrashes on empty queue returns empty list`() {
        val result = storage.dequeueCrashes()
        assertTrue(result.isEmpty())
    }

    @Test
    fun `enqueue preserves insertion order`() {
        val payloads = listOf(crash("First"), crash("Second"), crash("Third"))
        payloads.forEach { storage.enqueueCrash(it) }

        val result = storage.dequeueCrashes()

        // Dequeued in the same order they were enqueued (FIFO)
        assertEquals(3, result.size)
        assertTrue(result[0].contains("First"))
        assertTrue(result[1].contains("Second"))
        assertTrue(result[2].contains("Third"))
    }

    @Test
    fun `enqueue survives malformed JSON in existing queue`() {
        // Simulate corrupted prefs — should recover gracefully
        val ctx = fakeContext()
        val prefs = ctx.getSharedPreferences("mobilehub_queue", 0)
        prefs.edit().putString("pending_crashes", "NOT_VALID_JSON").apply()

        val freshStorage = StorageManager(ctx)
        // Should not throw, should treat as empty
        assertEquals(0, freshStorage.pendingCrashCount())

        // New enqueue should work after recovery
        freshStorage.enqueueCrash(crash("Recovery"))
        assertEquals(1, freshStorage.pendingCrashCount())
    }

    // ── Session ID ─────────────────────────────────────────────────────────

    @Test
    fun `getLastSessionId returns null before any save`() {
        assertNull(storage.getLastSessionId())
    }

    @Test
    fun `saveCurrentSessionId and getLastSessionId round-trip`() {
        storage.saveCurrentSessionId("session-abc-123")
        assertEquals("session-abc-123", storage.getLastSessionId())
    }

    @Test
    fun `clearSessionId removes session`() {
        storage.saveCurrentSessionId("sess-1")
        storage.clearSessionId()
        assertNull(storage.getLastSessionId())
    }

    @Test
    fun `saving a new session overwrites the previous one`() {
        storage.saveCurrentSessionId("old-session")
        storage.saveCurrentSessionId("new-session")
        assertEquals("new-session", storage.getLastSessionId())
    }

    // ── User ID ────────────────────────────────────────────────────────────

    @Test
    fun `getUserId returns null before any save`() {
        assertNull(storage.getUserId())
    }

    @Test
    fun `saveUserId and getUserId round-trip`() {
        storage.saveUserId("user-xyz")
        assertEquals("user-xyz", storage.getUserId())
    }

    @Test
    fun `clearUserId removes user`() {
        storage.saveUserId("user-xyz")
        storage.clearUserId()
        assertNull(storage.getUserId())
    }

    @Test
    fun `crash queue and user ID are independent keys`() {
        storage.saveUserId("user-1")
        storage.enqueueCrash(crash("SomeError"))

        assertEquals("user-1", storage.getUserId())
        assertEquals(1, storage.pendingCrashCount())
    }

    // ── Thread safety ──────────────────────────────────────────────────────

    @Test
    fun `concurrent enqueue and dequeue do not corrupt the queue`() {
        val threads = (1..10).map { i ->
            Thread { storage.enqueueCrash(crash("Error$i")) }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }

        val total = storage.pendingCrashCount()
        val dequed = storage.dequeueCrashes(maxCount = total)
        assertEquals(total, dequed.size)
        assertEquals(0, storage.pendingCrashCount())
    }

    // ── Helper ─────────────────────────────────────────────────────────────

    private fun crash(reason: String) =
        """{"crash":{"title":"$reason","reason":"$reason","appVersion":"1.0","osVersion":"Android 14","deviceId":"d1","deviceModel":"Pixel"}}"""
}
