package dev.gatiflow.sdk.crashes

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal data class CrashPayload(
    val title: String,
    val reason: String,
    val exceptionType: String?,
    val stackTrace: String?,
    val appVersion: String,
    val osVersion: String,
    val deviceId: String,
    val deviceModel: String,
    val userId: String?,
    val metadata: Map<String, String>?,
    val occurredAt: Long = System.currentTimeMillis(),
) {
    fun toJson(): String {
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).also {
            it.timeZone = TimeZone.getTimeZone("UTC")
        }
        val crashObj = JSONObject().apply {
            put("title", title)
            put("reason", reason)
            exceptionType?.let { put("exception_type", it) }
            stackTrace?.let { put("stack_trace", it) }
            put("app_version", appVersion)
            put("os_version", osVersion)
            put("device_id", deviceId)
            put("device_model", deviceModel)
            userId?.let { put("user_id", it) }
            metadata?.let { map ->
                put("metadata", JSONObject(map as Map<*, *>))
            }
            put("occurred_at", iso.format(Date(occurredAt)))
        }
        return JSONObject().put("crash", crashObj).toString()
    }

    companion object {
        fun fromThrowable(
            t: Throwable,
            appVersion: String,
            osVersion: String,
            deviceId: String,
            deviceModel: String,
            userId: String?,
            metadata: Map<String, String>? = null,
        ): CrashPayload {
            val title = t.message?.take(200) ?: t.javaClass.simpleName
            val reason = t.javaClass.name
            val stackTrace = t.stackTraceToString()
            return CrashPayload(
                title = title,
                reason = reason,
                exceptionType = t.javaClass.simpleName,
                stackTrace = stackTrace,
                appVersion = appVersion,
                osVersion = osVersion,
                deviceId = deviceId,
                deviceModel = deviceModel,
                userId = userId,
                metadata = metadata,
            )
        }

        fun fromJson(json: String): CrashPayload {
            val root = JSONObject(json)
            val crash = root.getJSONObject("crash")
            val metadataObj = crash.optJSONObject("metadata")
            val metadata = metadataObj?.let { obj ->
                obj.keys().asSequence().associateWith { obj.getString(it) }
            }
            val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).also {
                it.timeZone = TimeZone.getTimeZone("UTC")
            }
            val occurredAt = crash.optString("occurred_at").ifEmpty { null }
                ?.let { runCatching { iso.parse(it)?.time }.getOrNull() }
                ?: System.currentTimeMillis()
            return CrashPayload(
                title = crash.getString("title"),
                reason = crash.getString("reason"),
                exceptionType = crash.optString("exception_type").ifEmpty { null },
                stackTrace = crash.optString("stack_trace").ifEmpty { null },
                appVersion = crash.getString("app_version"),
                osVersion = crash.getString("os_version"),
                deviceId = crash.getString("device_id"),
                deviceModel = crash.getString("device_model"),
                userId = crash.optString("user_id").ifEmpty { null },
                metadata = metadata,
                occurredAt = occurredAt,
            )
        }
    }
}
