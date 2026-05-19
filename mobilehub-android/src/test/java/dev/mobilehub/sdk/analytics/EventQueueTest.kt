package dev.mobilehub.sdk.analytics

import dev.mobilehub.sdk.core.HttpClient
import dev.mobilehub.sdk.core.SessionManager
import dev.mobilehub.sdk.core.SessionPayload
import io.mockk.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class EventQueueTest {

    private val mockHttp = mockk<HttpClient>(relaxed = true)
    private val mockSessionManager = mockk<SessionManager>(relaxed = true)

    private val session = SessionPayload(
        sessionId = "s1", userId = null, deviceId = "d1",
        appVersion = "1.0", osVersion = "Android 14",
        deviceModel = "Pixel", country = "US",
    )

    @Before
    fun setUp() {
        every { mockSessionManager.buildSessionPayload() } returns session
    }

    private fun makeQueue(maxBatchSize: Int = 10, flushIntervalMs: Long = 60_000L) =
        EventQueue(
            http = mockHttp,
            sessionManager = mockSessionManager,
            maxBatchSize = maxBatchSize,
            flushIntervalMs = flushIntervalMs,
        )

    // ── Basic enqueue / flush ──────────────────────────────────────────────

    @Test
    fun `flush with empty buffer does nothing`() {
        val queue = makeQueue()
        queue.flush()
        verify(exactly = 0) { mockHttp.postJson(any(), any(), any(), any()) }
    }

    @Test
    fun `enqueued events are sent on explicit flush`() {
        val queue = makeQueue()
        queue.enqueue(EventPayload("app_open", null))
        queue.enqueue(EventPayload("screen_view", null))
        every { mockHttp.postJson(any(), any(), any(), any()) } just Runs

        queue.flush()

        verify(exactly = 1) { mockHttp.postJson("/api/sdk/events", any(), any(), any()) }
    }

    @Test
    fun `flush sends all buffered events in a single HTTP call`() {
        val queue = makeQueue()
        repeat(5) { queue.enqueue(EventPayload("event_$it", null)) }

        val bodySlot = slot<String>()
        every { mockHttp.postJson(any(), capture(bodySlot), any(), any()) } just Runs

        queue.flush()

        val eventsArr = org.json.JSONObject(bodySlot.captured).getJSONArray("events")
        assertEquals(5, eventsArr.length())
    }

    @Test
    fun `buffer is cleared after successful flush`() {
        val queue = makeQueue()
        queue.enqueue(EventPayload("e1", null))

        every { mockHttp.postJson(any(), any(), captureLambda(), any()) } answers {
            thirdArg<() -> Unit>().invoke() // onSuccess
        }

        queue.flush()
        queue.flush() // second flush — buffer should be empty

        verify(exactly = 1) { mockHttp.postJson(any(), any(), any(), any()) }
    }

    // ── Auto-flush on batch size ───────────────────────────────────────────

    @Test
    fun `auto-flushes when batch size is reached`() {
        val queue = makeQueue(maxBatchSize = 3)
        every { mockHttp.postJson(any(), any(), any(), any()) } just Runs

        queue.enqueue(EventPayload("e1", null))
        queue.enqueue(EventPayload("e2", null))
        queue.enqueue(EventPayload("e3", null)) // triggers auto-flush

        verify(exactly = 1) { mockHttp.postJson(any(), any(), any(), any()) }
    }

    @Test
    fun `does not auto-flush before batch size is reached`() {
        val queue = makeQueue(maxBatchSize = 5)

        queue.enqueue(EventPayload("e1", null))
        queue.enqueue(EventPayload("e2", null))

        verify(exactly = 0) { mockHttp.postJson(any(), any(), any(), any()) }
    }

    // ── Failure and re-queuing ─────────────────────────────────────────────

    @Test
    fun `events are re-queued at the front on network failure`() {
        val queue = makeQueue()
        queue.enqueue(EventPayload("critical_event", null))

        // First flush fails
        every { mockHttp.postJson(any(), any(), any(), captureLambda()) } answers {
            lastArg<(Exception) -> Unit>().invoke(IOException("timeout"))
        }
        queue.flush()

        // Second flush — now succeeds — events should still be there
        val bodySlot = slot<String>()
        every { mockHttp.postJson(any(), capture(bodySlot), any(), any()) } just Runs
        queue.flush()

        val eventsArr = org.json.JSONObject(bodySlot.captured).getJSONArray("events")
        assertTrue("Re-queued events should be resent", eventsArr.length() >= 1)
    }

    // ── stop flushes remaining ─────────────────────────────────────────────

    @Test
    fun `stop flushes remaining events before shutting down`() {
        val queue = makeQueue()
        queue.enqueue(EventPayload("final_event", null))
        every { mockHttp.postJson(any(), any(), any(), any()) } just Runs

        queue.stop()

        verify(exactly = 1) { mockHttp.postJson(any(), any(), any(), any()) }
    }

    // ── Timed auto-flush ──────────────────────────────────────────────────

    @Test
    fun `timed flush fires after interval`() {
        val latch = CountDownLatch(1)
        every { mockHttp.postJson(any(), any(), captureLambda(), any()) } answers {
            thirdArg<() -> Unit>().invoke()
            latch.countDown()
        }

        val queue = makeQueue(flushIntervalMs = 100L)
        queue.enqueue(EventPayload("timed_event", null))
        queue.start()

        val flushed = latch.await(3, TimeUnit.SECONDS)
        assertTrue("Timed flush should have fired", flushed)
        queue.stop()
    }

    // ── Thread safety ──────────────────────────────────────────────────────

    @Test
    fun `concurrent enqueue from multiple threads does not lose events`() {
        val queue = makeQueue(maxBatchSize = 1000)
        val threads = (1..20).map { i ->
            Thread { repeat(5) { queue.enqueue(EventPayload("event_${i}_$it", null)) } }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }

        val bodySlot = slot<String>()
        every { mockHttp.postJson(any(), capture(bodySlot), any(), any()) } just Runs

        queue.flush()

        val count = org.json.JSONObject(bodySlot.captured).getJSONArray("events").length()
        assertEquals("All 100 events should be flushed", 100, count)
    }
}
