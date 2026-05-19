package dev.mobilehub.sdk.core

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Disk-backed queue for offline crash and event buffering.
 * Uses SharedPreferences so no database setup is required.
 */
class StorageManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("mobilehub_queue", Context.MODE_PRIVATE)

    // ── Crash queue ────────────────────────────────────────────────────────

    fun enqueueCrash(crashJson: String) {
        synchronized(this) {
            val arr = getCrashQueue()
            arr.put(JSONObject(crashJson))
            prefs.edit().putString(KEY_CRASHES, arr.toString()).apply()
        }
    }

    fun dequeueCrashes(maxCount: Int = 10): List<String> {
        synchronized(this) {
            val arr = getCrashQueue()
            val result = mutableListOf<String>()
            val remaining = JSONArray()
            for (i in 0 until arr.length()) {
                if (i < maxCount) result.add(arr.getString(i))
                else remaining.put(arr.get(i))
            }
            prefs.edit().putString(KEY_CRASHES, remaining.toString()).apply()
            return result
        }
    }

    fun pendingCrashCount(): Int = getCrashQueue().length()

    private fun getCrashQueue(): JSONArray {
        val raw = prefs.getString(KEY_CRASHES, null) ?: return JSONArray()
        return try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
    }

    // ── Session persistence ────────────────────────────────────────────────

    fun saveCurrentSessionId(sessionId: String) {
        prefs.edit().putString(KEY_SESSION_ID, sessionId).apply()
    }

    fun getLastSessionId(): String? = prefs.getString(KEY_SESSION_ID, null)

    fun clearSessionId() = prefs.edit().remove(KEY_SESSION_ID).apply()

    // ── User identity ──────────────────────────────────────────────────────

    fun saveUserId(userId: String) {
        prefs.edit().putString(KEY_USER_ID, userId).apply()
    }

    fun getUserId(): String? = prefs.getString(KEY_USER_ID, null)

    fun clearUserId() = prefs.edit().remove(KEY_USER_ID).apply()

    companion object {
        private const val KEY_CRASHES = "pending_crashes"
        private const val KEY_SESSION_ID = "current_session_id"
        private const val KEY_USER_ID = "user_id"
    }
}
