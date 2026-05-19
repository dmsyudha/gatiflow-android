package dev.mobilehub.sdk.core

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.util.UUID

/**
 * Tracks app foreground/background transitions via ActivityLifecycleCallbacks.
 * A new session starts when the app comes to foreground after being fully backgrounded.
 */
internal class SessionManager(
    private val app: Application,
    private val deviceInfo: DeviceInfo,
    private val storage: StorageManager,
    private val onSessionStart: (sessionId: String) -> Unit,
    private val onSessionEnd: (sessionId: String) -> Unit,
) : Application.ActivityLifecycleCallbacks {

    @Volatile var currentSessionId: String = UUID.randomUUID().toString()
        private set

    private var activeActivities = 0
    private var sessionStartedAt = 0L

    fun register() {
        sessionStartedAt = System.currentTimeMillis()
        storage.saveCurrentSessionId(currentSessionId)
        onSessionStart(currentSessionId)
        app.registerActivityLifecycleCallbacks(this)
    }

    fun unregister() = app.unregisterActivityLifecycleCallbacks(this)

    // ── ActivityLifecycleCallbacks ─────────────────────────────────────────

    override fun onActivityStarted(activity: Activity) {
        activeActivities++
        if (activeActivities == 1) {
            // App came to foreground — start fresh session if one wasn't already live
            if (sessionStartedAt == 0L) {
                currentSessionId = UUID.randomUUID().toString()
                sessionStartedAt = System.currentTimeMillis()
                storage.saveCurrentSessionId(currentSessionId)
                onSessionStart(currentSessionId)
                Logger.d("Session started: $currentSessionId")
            }
        }
    }

    override fun onActivityStopped(activity: Activity) {
        activeActivities--
        if (activeActivities == 0) {
            // App went to background — end session
            val id = currentSessionId
            storage.clearSessionId()
            sessionStartedAt = 0L
            onSessionEnd(id)
            Logger.d("Session ended: $id")
        }
    }

    fun buildSessionPayload(): SessionPayload = SessionPayload(
        sessionId = currentSessionId,
        userId = storage.getUserId(),
        deviceId = deviceInfo.deviceId,
        appVersion = deviceInfo.appVersion,
        osVersion = deviceInfo.osVersion,
        deviceModel = deviceInfo.deviceModel,
        country = deviceInfo.country,
    )

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}

internal data class SessionPayload(
    val sessionId: String,
    val userId: String?,
    val deviceId: String,
    val appVersion: String,
    val osVersion: String,
    val deviceModel: String,
    val country: String,
)
