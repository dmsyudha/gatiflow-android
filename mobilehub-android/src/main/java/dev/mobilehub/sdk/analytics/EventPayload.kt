package dev.mobilehub.sdk.analytics

import dev.mobilehub.sdk.core.SessionPayload
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal data class EventPayload(
    val name: String,
    val properties: Map<String, Any?>?,
    val occurredAt: Long = System.currentTimeMillis(),
)

internal object EventSerializer {

    private val iso8601: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).also {
            it.timeZone = TimeZone.getTimeZone("UTC")
        }

    fun toRequestBody(events: List<EventPayload>, session: SessionPayload): String {
        val sessionObj = JSONObject().apply {
            put("sessionId", session.sessionId)
            session.userId?.let { put("userId", it) }
            put("deviceId", session.deviceId)
            put("appVersion", session.appVersion)
            put("osVersion", session.osVersion)
            put("deviceModel", session.deviceModel)
            put("country", session.country)
        }

        val eventsArr = JSONArray()
        events.forEach { event ->
            val obj = JSONObject().apply {
                put("name", event.name)
                put("occurredAt", iso8601.format(Date(event.occurredAt)))
                event.properties?.let { props ->
                    put("properties", JSONObject(props as Map<*, *>))
                }
            }
            eventsArr.put(obj)
        }

        return JSONObject()
            .put("session", sessionObj)
            .put("events", eventsArr)
            .toString()
    }
}
