package dev.mobilehub.sdk.core

import android.app.Activity
import android.app.Application
import io.mockk.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SessionManagerTest {

    private val mockApp = mockk<Application>(relaxed = true)
    private val mockDeviceInfo = mockk<DeviceInfo>(relaxed = true)
    private val mockStorage = mockk<StorageManager>(relaxed = true)
    private val mockActivity = mockk<Activity>(relaxed = true)

    private val sessionStartEvents = mutableListOf<String>()
    private val sessionEndEvents = mutableListOf<String>()

    private lateinit var manager: SessionManager

    @Before
    fun setUp() {
        every { mockDeviceInfo.deviceId } returns "device-1"
        every { mockDeviceInfo.appVersion } returns "1.0"
        every { mockDeviceInfo.osVersion } returns "Android 14"
        every { mockDeviceInfo.deviceModel } returns "Pixel 8"
        every { mockDeviceInfo.country } returns "US"

        manager = SessionManager(
            app = mockApp,
            deviceInfo = mockDeviceInfo,
            storage = mockStorage,
            onSessionStart = { sessionStartEvents.add(it) },
            onSessionEnd = { sessionEndEvents.add(it) },
        )
    }

    // ── register ───────────────────────────────────────────────────────────

    @Test
    fun `register fires onSessionStart immediately`() {
        manager.register()
        assertEquals(1, sessionStartEvents.size)
    }

    @Test
    fun `register saves session ID to storage`() {
        manager.register()
        verify { mockStorage.saveCurrentSessionId(any()) }
    }

    @Test
    fun `register attaches lifecycle callbacks to app`() {
        manager.register()
        verify { mockApp.registerActivityLifecycleCallbacks(manager) }
    }

    // ── unregister ─────────────────────────────────────────────────────────

    @Test
    fun `unregister detaches lifecycle callbacks`() {
        manager.register()
        manager.unregister()
        verify { mockApp.unregisterActivityLifecycleCallbacks(manager) }
    }

    // ── session ID ─────────────────────────────────────────────────────────

    @Test
    fun `currentSessionId is non-null after register`() {
        manager.register()
        assertNotNull(manager.currentSessionId)
        assertTrue(manager.currentSessionId.isNotBlank())
    }

    @Test
    fun `onActivityStarted from background creates a new session ID`() {
        manager.register()
        val firstSessionId = manager.currentSessionId

        // Simulate going to background then foreground
        manager.onActivityStarted(mockActivity) // +1 → 1
        manager.onActivityStopped(mockActivity)  // -1 → 0, session ends
        manager.onActivityStarted(mockActivity)  // +1 → 1, new session

        assertNotEquals(
            "Session ID should change on new foreground",
            firstSessionId,
            manager.currentSessionId,
        )
    }

    // ── foreground / background transitions ────────────────────────────────

    @Test
    fun `session ends when last activity stops`() {
        manager.register()

        manager.onActivityStarted(mockActivity)
        manager.onActivityStarted(mockActivity) // two activities open
        manager.onActivityStopped(mockActivity) // still one open
        assertEquals(0, sessionEndEvents.size)

        manager.onActivityStopped(mockActivity) // all stopped → session ends
        assertEquals(1, sessionEndEvents.size)
    }

    @Test
    fun `session does not end when some activities are still running`() {
        manager.register()
        manager.onActivityStarted(mockActivity)
        manager.onActivityStarted(mockActivity)

        manager.onActivityStopped(mockActivity) // one still running

        assertEquals(0, sessionEndEvents.size)
    }

    @Test
    fun `new session starts when app returns to foreground after background`() {
        manager.register()
        manager.onActivityStarted(mockActivity)
        manager.onActivityStopped(mockActivity) // background

        manager.onActivityStarted(mockActivity) // foreground again

        assertEquals(2, sessionStartEvents.size) // register + new foreground
    }

    @Test
    fun `session end callback receives the session ID that just ended`() {
        manager.register()
        val sessionId = manager.currentSessionId

        manager.onActivityStarted(mockActivity)
        manager.onActivityStopped(mockActivity) // ends session

        assertEquals(sessionId, sessionEndEvents.first())
    }

    @Test
    fun `session end clears session ID from storage`() {
        manager.register()
        manager.onActivityStarted(mockActivity)
        manager.onActivityStopped(mockActivity)

        verify { mockStorage.clearSessionId() }
    }

    // ── buildSessionPayload ────────────────────────────────────────────────

    @Test
    fun `buildSessionPayload returns current session metadata`() {
        every { mockStorage.getUserId() } returns "user-42"
        manager.register()

        val payload = manager.buildSessionPayload()

        assertEquals(manager.currentSessionId, payload.sessionId)
        assertEquals("user-42", payload.userId)
        assertEquals("device-1", payload.deviceId)
        assertEquals("1.0", payload.appVersion)
        assertEquals("Android 14", payload.osVersion)
        assertEquals("Pixel 8", payload.deviceModel)
        assertEquals("US", payload.country)
    }

    @Test
    fun `buildSessionPayload reflects null userId when not set`() {
        every { mockStorage.getUserId() } returns null
        manager.register()

        val payload = manager.buildSessionPayload()
        assertNull(payload.userId)
    }

    // ── Unused lifecycle callbacks compile without issues ──────────────────

    @Test
    fun `unused lifecycle callbacks are no-ops`() {
        manager.onActivityCreated(mockActivity, null)
        manager.onActivityResumed(mockActivity)
        manager.onActivityPaused(mockActivity)
        manager.onActivitySaveInstanceState(mockActivity, mockk(relaxed = true))
        manager.onActivityDestroyed(mockActivity)
        // Just verifying none of these throw
    }
}
