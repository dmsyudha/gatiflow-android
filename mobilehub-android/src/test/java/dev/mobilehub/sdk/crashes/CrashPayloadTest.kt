package dev.mobilehub.sdk.crashes

import org.junit.Assert.*
import org.junit.Test

class CrashPayloadTest {

    // ── fromThrowable ──────────────────────────────────────────────────────

    @Test
    fun `fromThrowable captures all fields from exception`() {
        val ex = IllegalStateException("bad state")
        val payload = buildPayload(ex)

        assertEquals("bad state", payload.title)
        assertEquals("java.lang.IllegalStateException", payload.reason)
        assertEquals("IllegalStateException", payload.exceptionType)
        assertEquals("1.2.3", payload.appVersion)
        assertEquals("Android 14 (API 34)", payload.osVersion)
        assertEquals("device-001", payload.deviceId)
        assertEquals("Samsung Galaxy S23", payload.deviceModel)
        assertEquals("user-42", payload.userId)
        assertNotNull(payload.stackTrace)
        assertTrue(payload.stackTrace!!.contains("IllegalStateException"))
    }

    @Test
    fun `fromThrowable with null message uses class name as title`() {
        val ex = NullPointerException() // message is null
        val payload = buildPayload(ex)
        assertEquals("NullPointerException", payload.title)
    }

    @Test
    fun `fromThrowable truncates very long message to 200 chars`() {
        val longMessage = "x".repeat(500)
        val ex = RuntimeException(longMessage)
        val payload = buildPayload(ex)
        assertEquals(200, payload.title.length)
    }

    @Test
    fun `fromThrowable without userId sets null`() {
        val ex = RuntimeException("error")
        val payload = CrashPayload.fromThrowable(
            t = ex, appVersion = "1.0", osVersion = "Android 13",
            deviceId = "d1", deviceModel = "Pixel", userId = null,
        )
        assertNull(payload.userId)
    }

    @Test
    fun `fromThrowable passes metadata through`() {
        val ex = RuntimeException("error")
        val payload = CrashPayload.fromThrowable(
            t = ex, appVersion = "1.0", osVersion = "Android 13",
            deviceId = "d1", deviceModel = "Pixel", userId = null,
            metadata = mapOf("screen" to "Home", "action" to "tap"),
        )
        assertEquals("Home", payload.metadata?.get("screen"))
        assertEquals("tap", payload.metadata?.get("action"))
    }

    // ── toJson / fromJson roundtrip ────────────────────────────────────────

    @Test
    fun `roundtrip preserves all non-null fields`() {
        val original = fullPayload()
        val restored = CrashPayload.fromJson(original.toJson())

        assertEquals(original.title, restored.title)
        assertEquals(original.reason, restored.reason)
        assertEquals(original.exceptionType, restored.exceptionType)
        assertEquals(original.stackTrace, restored.stackTrace)
        assertEquals(original.appVersion, restored.appVersion)
        assertEquals(original.osVersion, restored.osVersion)
        assertEquals(original.deviceId, restored.deviceId)
        assertEquals(original.deviceModel, restored.deviceModel)
        assertEquals(original.userId, restored.userId)
        assertEquals(original.metadata, restored.metadata)
    }

    @Test
    fun `roundtrip with all nullable fields null`() {
        val original = CrashPayload(
            title = "Error", reason = "java.lang.Error",
            exceptionType = null, stackTrace = null,
            appVersion = "1.0", osVersion = "Android 12",
            deviceId = "d1", deviceModel = "Pixel 6",
            userId = null, metadata = null,
        )
        val restored = CrashPayload.fromJson(original.toJson())

        assertNull(restored.exceptionType)
        assertNull(restored.stackTrace)
        assertNull(restored.userId)
        assertNull(restored.metadata)
    }

    @Test
    fun `toJson wraps payload under crash key`() {
        val json = fullPayload().toJson()
        assertTrue("root must have 'crash' key", json.contains("\"crash\""))
    }

    @Test
    fun `toJson produces valid JSON that can be parsed`() {
        val json = fullPayload().toJson()
        // Should not throw
        org.json.JSONObject(json)
    }

    @Test
    fun `metadata with multiple entries roundtrips correctly`() {
        val original = CrashPayload(
            title = "T", reason = "R", exceptionType = null, stackTrace = null,
            appVersion = "1.0", osVersion = "A", deviceId = "d", deviceModel = "m",
            userId = null,
            metadata = mapOf("k1" to "v1", "k2" to "v2", "k3" to "v3"),
        )
        val restored = CrashPayload.fromJson(original.toJson())
        assertEquals(3, restored.metadata?.size)
        assertEquals("v1", restored.metadata?.get("k1"))
        assertEquals("v3", restored.metadata?.get("k3"))
    }

    // ── Special characters ─────────────────────────────────────────────────

    @Test
    fun `stack trace with newlines and tabs roundtrips correctly`() {
        val stack = "at com.example.Foo.bar(Foo.kt:10)\n\tat com.example.App.run(App.kt:5)"
        val original = CrashPayload(
            title = "T", reason = "R", exceptionType = null,
            stackTrace = stack, appVersion = "1.0", osVersion = "A",
            deviceId = "d", deviceModel = "m", userId = null, metadata = null,
        )
        val restored = CrashPayload.fromJson(original.toJson())
        assertEquals(stack, restored.stackTrace)
    }

    @Test
    fun `title with unicode characters is preserved`() {
        val original = CrashPayload(
            title = "Ошибка: null pointer 🚨", reason = "NPE",
            exceptionType = null, stackTrace = null,
            appVersion = "1.0", osVersion = "A", deviceId = "d",
            deviceModel = "m", userId = null, metadata = null,
        )
        val restored = CrashPayload.fromJson(original.toJson())
        assertEquals(original.title, restored.title)
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private fun buildPayload(ex: Throwable) = CrashPayload.fromThrowable(
        t = ex,
        appVersion = "1.2.3",
        osVersion = "Android 14 (API 34)",
        deviceId = "device-001",
        deviceModel = "Samsung Galaxy S23",
        userId = "user-42",
    )

    private fun fullPayload() = CrashPayload(
        title = "NullPointerException at MainActivity",
        reason = "java.lang.NullPointerException",
        exceptionType = "NullPointerException",
        stackTrace = "at com.example.MainActivity.onCreate(MainActivity.kt:42)",
        appVersion = "2.1.0 (210)",
        osVersion = "Android 13 (API 33)",
        deviceId = "abc-123",
        deviceModel = "Samsung Galaxy S23",
        userId = "user-999",
        metadata = mapOf("screen" to "HomeScreen", "build" to "release"),
    )
}
