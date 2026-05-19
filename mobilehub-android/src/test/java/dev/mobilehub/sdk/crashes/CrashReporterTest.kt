package dev.mobilehub.sdk.crashes

import dev.mobilehub.sdk.core.DeviceInfo
import dev.mobilehub.sdk.core.HttpClient
import dev.mobilehub.sdk.core.StorageManager
import io.mockk.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException

class CrashReporterTest {

    private val mockDeviceInfo = mockk<DeviceInfo>(relaxed = true)
    private val mockStorage = mockk<StorageManager>(relaxed = true)
    private val mockHttp = mockk<HttpClient>(relaxed = true)
    private val getUserId = mockk<() -> String?>()

    private lateinit var reporter: CrashReporter

    @Before
    fun setUp() {
        every { mockDeviceInfo.appVersion } returns "1.0.0"
        every { mockDeviceInfo.osVersion } returns "Android 14"
        every { mockDeviceInfo.deviceId } returns "test-device"
        every { mockDeviceInfo.deviceModel } returns "Test Phone"
        every { getUserId() } returns null

        reporter = CrashReporter(
            deviceInfo = mockDeviceInfo,
            storage = mockStorage,
            http = mockHttp,
            getUserId = getUserId,
            maxQueueSize = 5,
        )
    }

    @After
    fun tearDown() {
        reporter.uninstall()
    }

    // ── install / uninstall ────────────────────────────────────────────────

    @Test
    fun `install sets global uncaught exception handler`() {
        val before = Thread.getDefaultUncaughtExceptionHandler()
        reporter.install()
        val after = Thread.getDefaultUncaughtExceptionHandler()

        assertNotSame("Handler should have changed after install", before, after)
    }

    @Test
    fun `uninstall restores the previous handler`() {
        val original = Thread.getDefaultUncaughtExceptionHandler()
        reporter.install()
        reporter.uninstall()

        assertSame(original, Thread.getDefaultUncaughtExceptionHandler())
    }

    @Test
    fun `double install does not nest handlers infinitely`() {
        reporter.install()
        reporter.install() // second call — should replace, not double-wrap
        reporter.uninstall()
        // Should not throw
    }

    // ── crash queuing ──────────────────────────────────────────────────────

    @Test
    fun `uncaught exception triggers enqueueCrash`() {
        every { mockStorage.pendingCrashCount() } returns 0
        reporter.install()

        val handler = Thread.getDefaultUncaughtExceptionHandler()!!
        handler.uncaughtException(Thread.currentThread(), RuntimeException("boom"))

        verify { mockStorage.enqueueCrash(any()) }
    }

    @Test
    fun `queued crash JSON contains the exception reason`() {
        every { mockStorage.pendingCrashCount() } returns 0
        val slot = slot<String>()
        every { mockStorage.enqueueCrash(capture(slot)) } just Runs

        reporter.install()
        Thread.getDefaultUncaughtExceptionHandler()!!
            .uncaughtException(Thread.currentThread(), IllegalArgumentException("bad arg"))

        assertTrue(
            "Queued JSON should contain the exception class",
            slot.captured.contains("IllegalArgumentException"),
        )
    }

    @Test
    fun `crash includes userId from getUserId lambda`() {
        every { getUserId() } returns "user-99"
        every { mockStorage.pendingCrashCount() } returns 0
        val slot = slot<String>()
        every { mockStorage.enqueueCrash(capture(slot)) } just Runs

        reporter.install()
        Thread.getDefaultUncaughtExceptionHandler()!!
            .uncaughtException(Thread.currentThread(), RuntimeException("err"))

        assertTrue(slot.captured.contains("user-99"))
    }

    @Test
    fun `when queue is full oldest crash is dropped before enqueuing new one`() {
        every { mockStorage.pendingCrashCount() } returns 5 // at maxQueueSize
        reporter.install()

        Thread.getDefaultUncaughtExceptionHandler()!!
            .uncaughtException(Thread.currentThread(), RuntimeException("overflow"))

        verify { mockStorage.dequeueCrashes(1) } // drop oldest
        verify { mockStorage.enqueueCrash(any()) } // still queues new crash
    }

    // ── flushPending ──────────────────────────────────────────────────────

    @Test
    fun `flushPending does nothing when queue is empty`() {
        every { mockStorage.dequeueCrashes() } returns emptyList()

        reporter.flushPending()

        verify(exactly = 0) { mockHttp.postJson(any(), any(), any(), any()) }
    }

    @Test
    fun `flushPending sends each queued crash to HTTP`() {
        val pending = listOf(crashJson("E1"), crashJson("E2"))
        every { mockStorage.dequeueCrashes() } returns pending
        every { mockHttp.postJson(any(), any(), any(), any()) } just Runs

        reporter.flushPending()

        verify(exactly = 2) { mockHttp.postJson("/api/sdk/crashes", any(), any(), any()) }
    }

    @Test
    fun `flushPending re-queues crash on network failure`() {
        val json = crashJson("NetworkError")
        every { mockStorage.dequeueCrashes() } returns listOf(json)
        every { mockHttp.postJson(any(), any(), any(), captureLambda()) } answers {
            lastArg<(Exception) -> Unit>().invoke(IOException("timeout"))
        }

        reporter.flushPending()

        verify { mockStorage.enqueueCrash(json) }
    }

    @Test
    fun `flushPending does not re-queue on success`() {
        val json = crashJson("SuccessCase")
        every { mockStorage.dequeueCrashes() } returns listOf(json)
        every { mockHttp.postJson(any(), any(), captureLambda(), any()) } answers {
            thirdArg<() -> Unit>().invoke() // invoke onSuccess
        }

        reporter.flushPending()

        verify(exactly = 0) { mockStorage.enqueueCrash(any()) }
    }

    // ── reportHandled ──────────────────────────────────────────────────────

    @Test
    fun `reportHandled posts to HTTP immediately`() {
        every { mockHttp.postJson(any(), any(), any(), any()) } just Runs

        reporter.reportHandled(IllegalStateException("handled"))

        verify { mockHttp.postJson("/api/sdk/crashes", any(), any(), any()) }
    }

    @Test
    fun `reportHandled queues crash on network failure`() {
        every { mockHttp.postJson(any(), any(), any(), captureLambda()) } answers {
            lastArg<(Exception) -> Unit>().invoke(IOException("no network"))
        }

        reporter.reportHandled(IllegalStateException("handled"))

        verify { mockStorage.enqueueCrash(any()) }
    }

    @Test
    fun `reportHandled includes metadata in payload`() {
        val slot = slot<String>()
        every { mockHttp.postJson(any(), capture(slot), any(), any()) } just Runs

        reporter.reportHandled(RuntimeException("err"), metadata = mapOf("screen" to "Profile"))

        assertTrue(slot.captured.contains("Profile"))
    }

    // ── Helper ─────────────────────────────────────────────────────────────

    private fun crashJson(reason: String) =
        """{"crash":{"title":"$reason","reason":"$reason","appVersion":"1.0","osVersion":"Android 14","deviceId":"d1","deviceModel":"Pixel"}}"""
}
