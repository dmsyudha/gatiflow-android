package dev.gatiflow.sdk.crashes

import android.app.Application
import dev.gatiflow.sdk.core.Config
import dev.gatiflow.sdk.core.DeviceInfo
import dev.gatiflow.sdk.core.HttpClient
import dev.gatiflow.sdk.core.Logger
import dev.gatiflow.sdk.core.StorageManager
import dev.gatiflow.sdk.services.GatiFlowService

/**
 * Crash reporting service. Attach to [GatiFlow.start] via:
 *
 * ```kotlin
 * GatiFlow.start(this, appToken = "…", services = listOf(Crashes::class.java))
 * ```
 *
 * Public API surface:
 * - [trackError] — report a handled exception without crashing
 * - [setEnabled] — opt-out of crash reporting at runtime
 */
class Crashes : GatiFlowService() {

    private lateinit var reporter: CrashReporter
    private lateinit var anrDetector: AnrDetector
    private var enabled = true

    override fun onCreate(app: Application, config: Config, deviceInfo: DeviceInfo, storage: StorageManager, http: HttpClient) {
        reporter = CrashReporter(
            deviceInfo = deviceInfo,
            storage = storage,
            http = http,
            getUserId = { storage.getUserId() },
            maxQueueSize = config.maxCrashQueueSize,
        )
        anrDetector = AnrDetector(
            timeoutMs = config.anrTimeoutMs,
            onAnrDetected = { t -> if (enabled) reporter.reportHandled(t) },
        )
    }

    override fun onStart() {
        if (!enabled) return
        reporter.install()
        anrDetector.start()
        reporter.flushPending()
        Logger.i("Crashes service started")
    }

    override fun onStop() {
        reporter.uninstall()
        anrDetector.stop()
        Logger.i("Crashes service stopped")
    }

    // ── Public API ─────────────────────────────────────────────────────────

    fun trackError(t: Throwable, metadata: Map<String, String>? = null) {
        if (!enabled) return
        reporter.reportHandled(t, metadata)
    }

    fun setEnabled(isEnabled: Boolean) {
        enabled = isEnabled
        if (isEnabled) {
            reporter.install()
            anrDetector.start()
        } else {
            reporter.uninstall()
            anrDetector.stop()
        }
    }
}
