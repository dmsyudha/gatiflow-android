package dev.gatiflow.sdk.analytics

import dev.gatiflow.sdk.core.SessionPayload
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
            put("session_id", session.sessionId)
            session.userId?.let { put("user_id", it) }
            put("device_id", session.deviceId)
            put("app_version", session.appVersion)
            put("os_version", session.osVersion)
            put("device_model", session.deviceModel)
            put("country", session.country)
        }

        val eventsArr = JSONArray()
        events.forEach { event ->
            val obj = JSONObject().apply {
                put("name", event.name)
                put("occurred_at", iso8601.format(Date(event.occurredAt)))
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
