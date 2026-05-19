package dev.mobilehub.sdk.analytics

import dev.mobilehub.sdk.core.SessionPayload
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class EventSerializerTest {

    private val session = SessionPayload(
        sessionId = "sess-001",
        userId = "user-001",
        deviceId = "dev-001",
        appVersion = "2.0.0",
        osVersion = "Android 14",
        deviceModel = "Pixel 8",
        country = "US",
    )

    // ── Session block ──────────────────────────────────────────────────────

    @Test
    fun `serialized body contains correct session fields`() {
        val body = EventSerializer.toRequestBody(emptyList(), session)
        val sessionObj = JSONObject(body).getJSONObject("session")

        assertEquals("sess-001", sessionObj.getString("sessionId"))
        assertEquals("user-001", sessionObj.getString("userId"))
        assertEquals("dev-001", sessionObj.getString("deviceId"))
        assertEquals("2.0.0", sessionObj.getString("appVersion"))
        assertEquals("Android 14", sessionObj.getString("osVersion"))
        assertEquals("Pixel 8", sessionObj.getString("deviceModel"))
        assertEquals("US", sessionObj.getString("country"))
    }

    @Test
    fun `session with null userId omits the userId key`() {
        val sessionNoUser = session.copy(userId = null)
        val body = EventSerializer.toRequestBody(emptyList(), sessionNoUser)
        val sessionObj = JSONObject(body).getJSONObject("session")

        assertFalse("userId key should be absent", sessionObj.has("userId"))
    }

    // ── Events array ───────────────────────────────────────────────────────

    @Test
    fun `empty events list produces empty array`() {
        val body = EventSerializer.toRequestBody(emptyList(), session)
        val arr = JSONObject(body).getJSONArray("events")
        assertEquals(0, arr.length())
    }

    @Test
    fun `event name is serialized`() {
        val events = listOf(EventPayload(name = "button_tap", properties = null))
        val body = EventSerializer.toRequestBody(events, session)
        val arr = JSONObject(body).getJSONArray("events")

        assertEquals("button_tap", arr.getJSONObject(0).getString("name"))
    }

    @Test
    fun `event occurredAt is ISO-8601 formatted`() {
        val events = listOf(EventPayload(name = "test", properties = null, occurredAt = 0L))
        val body = EventSerializer.toRequestBody(events, session)
        val timestamp = JSONObject(body).getJSONArray("events")
            .getJSONObject(0).getString("occurredAt")

        // ISO-8601 pattern: 1970-01-01T00:00:00.000Z
        assertTrue("Should match ISO-8601", timestamp.matches(Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z""")))
    }

    @Test
    fun `event properties are serialized as nested object`() {
        val events = listOf(
            EventPayload(
                name = "purchase",
                properties = mapOf("product_id" to "abc", "price" to 9.99),
            )
        )
        val body = EventSerializer.toRequestBody(events, session)
        val props = JSONObject(body).getJSONArray("events")
            .getJSONObject(0).getJSONObject("properties")

        assertEquals("abc", props.getString("product_id"))
        assertEquals(9.99, props.getDouble("price"), 0.001)
    }

    @Test
    fun `event without properties has no properties key`() {
        val events = listOf(EventPayload(name = "app_open", properties = null))
        val body = EventSerializer.toRequestBody(events, session)
        val eventObj = JSONObject(body).getJSONArray("events").getJSONObject(0)

        assertFalse("properties key should be absent", eventObj.has("properties"))
    }

    @Test
    fun `multiple events are all included in order`() {
        val events = listOf(
            EventPayload(name = "first", properties = null),
            EventPayload(name = "second", properties = null),
            EventPayload(name = "third", properties = null),
        )
        val body = EventSerializer.toRequestBody(events, session)
        val arr = JSONObject(body).getJSONArray("events")

        assertEquals(3, arr.length())
        assertEquals("first", arr.getJSONObject(0).getString("name"))
        assertEquals("second", arr.getJSONObject(1).getString("name"))
        assertEquals("third", arr.getJSONObject(2).getString("name"))
    }

    // ── Top-level structure ────────────────────────────────────────────────

    @Test
    fun `output has both session and events keys at root`() {
        val body = EventSerializer.toRequestBody(emptyList(), session)
        val root = JSONObject(body)

        assertTrue(root.has("session"))
        assertTrue(root.has("events"))
    }

    @Test
    fun `output is valid JSON`() {
        val events = listOf(EventPayload("e1", mapOf("k" to "v")))
        val body = EventSerializer.toRequestBody(events, session)
        // Should not throw
        JSONObject(body)
    }

    @Test
    fun `large batch of events serializes correctly`() {
        val events = (1..100).map { EventPayload("event_$it", null) }
        val body = EventSerializer.toRequestBody(events, session)
        val arr = JSONObject(body).getJSONArray("events")
        assertEquals(100, arr.length())
    }
}
