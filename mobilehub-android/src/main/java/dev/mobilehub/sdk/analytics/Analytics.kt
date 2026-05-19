package dev.mobilehub.sdk.analytics

import android.app.Application
import dev.mobilehub.sdk.core.Config
import dev.mobilehub.sdk.core.DeviceInfo
import dev.mobilehub.sdk.core.HttpClient
import dev.mobilehub.sdk.core.Logger
import dev.mobilehub.sdk.core.StorageManager
import dev.mobilehub.sdk.services.MobileHubService

/**
 * Analytics service. Attach to [MobileHub.start] via:
 *
 * ```kotlin
 * MobileHub.start(this, appToken = "…", services = listOf(Analytics::class.java))
 * ```
 *
 * Public API surface:
 * - [trackEvent] — record a named event with optional properties
 * - [setEnabled] — opt-out of analytics at runtime
 */
class Analytics : MobileHubService() {

    private lateinit var queue: EventQueue
    private var enabled = true

    override fun onCreate(
        app: Application,
        config: Config,
        deviceInfo: DeviceInfo,
        storage: StorageManager,
        http: HttpClient,
    ) {
        // sessionManager is injected via onStart when the SDK is fully initialized
    }

    internal fun initQueue(http: HttpClient, sessionManager: dev.mobilehub.sdk.core.SessionManager, config: Config) {
        queue = EventQueue(
            http = http,
            sessionManager = sessionManager,
            maxBatchSize = config.maxEventBatchSize,
            flushIntervalMs = config.flushIntervalMs,
        )
    }

    override fun onStart() {
        if (!enabled) return
        queue.start()
        Logger.i("Analytics service started")
    }

    override fun onStop() {
        queue.stop()
        Logger.i("Analytics service stopped")
    }

    // ── Public API ─────────────────────────────────────────────────────────

    fun trackEvent(name: String, properties: Map<String, Any?>? = null) {
        if (!enabled) return
        require(name.isNotBlank()) { "Event name must not be blank" }
        queue.enqueue(EventPayload(name = name, properties = properties))
    }

    fun flush() = queue.flush()

    fun setEnabled(isEnabled: Boolean) {
        enabled = isEnabled
        if (!isEnabled) queue.stop()
        else queue.start()
    }
}
