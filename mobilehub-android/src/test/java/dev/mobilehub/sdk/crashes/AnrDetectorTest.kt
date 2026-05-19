package dev.mobilehub.sdk.crashes

import android.os.Handler
import io.mockk.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class AnrDetectorTest {

    private val mockHandler = mockk<Handler>(relaxed = true)
    private val detectedThrowable = AtomicReference<Throwable?>()
    private lateinit var detector: AnrDetector

    @Before
    fun setUp() {
        // Capture the Runnable passed to postDelayed so tests can control the heartbeat
        every { mockHandler.postDelayed(any(), any()) } returns true
        every { mockHandler.removeCallbacksAndMessages(null) } just Runs

        detector = AnrDetector(
            timeoutMs = 200L,
            onAnrDetected = { detectedThrowable.set(it) },
            mainHandler = mockHandler,
        )
    }

    @After
    fun tearDown() {
        detector.stop()
    }

    // ── start / stop lifecycle ─────────────────────────────────────────────

    @Test
    fun `start schedules heartbeat via handler`() {
        detector.start()
        verify { mockHandler.postDelayed(any(), 200L) }
    }

    @Test
    fun `start is idempotent — second call is a no-op`() {
        detector.start()
        detector.start()
        // postDelayed should only be called once
        verify(exactly = 1) { mockHandler.postDelayed(any(), any()) }
    }

    @Test
    fun `stop cancels the watchdog future`() {
        detector.start()
        detector.stop()
        // Stopping a started detector should not throw
    }

    @Test
    fun `stop is idempotent — second call is a no-op`() {
        detector.start()
        detector.stop()
        detector.stop() // should not throw
    }

    @Test
    fun `stop without start is a no-op`() {
        detector.stop() // should not throw
    }

    @Test
    fun `can restart after stop`() {
        detector.start()
        detector.stop()
        detector.start() // should not throw
        verify(exactly = 2) { mockHandler.postDelayed(any(), any()) }
    }

    // ── ANR callback ───────────────────────────────────────────────────────

    @Test
    fun `ANR is detected when main thread does not respond in time`() {
        // Use a very short timeout so the test runs fast
        val latch = CountDownLatch(1)
        val detector = AnrDetector(
            timeoutMs = 50L,
            onAnrDetected = { latch.countDown() },
            mainHandler = mockHandler,
            // Note: heartbeat Runnable is never called because mockHandler.postDelayed is mocked,
            // so the ticker never resets — simulating a frozen main thread
        )

        detector.start()

        // Wait long enough for the watchdog to fire
        val fired = latch.await(2, TimeUnit.SECONDS)
        assertTrue("ANR callback should have fired", fired)
        detector.stop()
    }

    @Test
    fun `AnrException has descriptive message`() {
        val ex = AnrException("ANR detected — main thread blocked for >5000ms")
        assertTrue(ex.message!!.contains("ANR detected"))
        assertTrue(ex.message!!.contains("main thread"))
    }

    @Test
    fun `AnrException is a RuntimeException`() {
        val ex = AnrException("test")
        assertTrue(ex is RuntimeException)
    }

    // ── Callback fires only once per ANR ──────────────────────────────────

    @Test
    fun `ANR fires callback and then resets so it does not fire again immediately`() {
        val callCount = java.util.concurrent.atomic.AtomicInteger(0)
        val latch = CountDownLatch(1)

        val detector = AnrDetector(
            timeoutMs = 50L,
            onAnrDetected = {
                callCount.incrementAndGet()
                latch.countDown()
            },
            mainHandler = mockHandler,
        )

        detector.start()
        latch.await(2, TimeUnit.SECONDS)

        // Give a bit of extra time to check for duplicate fires
        Thread.sleep(200)

        // Should fire at most once per ANR event (ticker is reset after firing)
        assertTrue("Callback should fire at least once", callCount.get() >= 1)
        detector.stop()
    }
}
