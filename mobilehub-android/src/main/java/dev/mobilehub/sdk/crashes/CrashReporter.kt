package dev.mobilehub.sdk.crashes

import dev.mobilehub.sdk.core.DeviceInfo
import dev.mobilehub.sdk.core.HttpClient
import dev.mobilehub.sdk.core.Logger
import dev.mobilehub.sdk.core.StorageManager

/**
 * Installs itself as the default uncaught exception handler.
 * On crash: serializes the payload to disk immediately (no I/O risk from dying process),
 * then calls the previous handler so the system crash dialog still shows.
 *
 * On next app start, [flushPending] sends any queued crashes to the API.
 */
internal class CrashReporter(
    private val deviceInfo: DeviceInfo,
    private val storage: StorageManager,
    private val http: HttpClient,
    private val getUserId: () -> String?,
    private val maxQueueSize: Int,
) {
    private var previousHandler: Thread.UncaughtExceptionHandler? = null

    fun install() {
        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            handleCrash(throwable)
            previousHandler?.uncaughtException(thread, throwable)
        }
        Logger.d("CrashReporter installed")
    }

    fun uninstall() {
        Thread.setDefaultUncaughtExceptionHandler(previousHandler)
        previousHandler = null
    }

    private fun handleCrash(t: Throwable) {
        // Running on the crashing thread — keep this fast and no-throw
        try {
            if (storage.pendingCrashCount() >= maxQueueSize) {
                Logger.w("Crash queue full, dropping oldest entry")
                storage.dequeueCrashes(1)
            }
            val payload = CrashPayload.fromThrowable(
                t = t,
                appVersion = deviceInfo.appVersion,
                osVersion = deviceInfo.osVersion,
                deviceId = deviceInfo.deviceId,
                deviceModel = deviceInfo.deviceModel,
                userId = getUserId(),
            )
            storage.enqueueCrash(payload.toJson())
            Logger.d("Crash queued: ${payload.reason}")
        } catch (e: Exception) {
            Logger.e("Failed to queue crash", e)
        }
    }

    fun flushPending() {
        val pending = storage.dequeueCrashes()
        if (pending.isEmpty()) return
        Logger.d("Flushing ${pending.size} pending crash(es)")
        pending.forEach { json ->
            http.postJson(
                path = "/api/sdk/crashes",
                body = json,
                onSuccess = { Logger.d("Crash reported successfully") },
                onFailure = { e ->
                    Logger.w("Failed to report crash, re-queuing", e)
                    storage.enqueueCrash(json)
                },
            )
        }
    }

    fun reportHandled(t: Throwable, metadata: Map<String, String>? = null) {
        val payload = CrashPayload.fromThrowable(
            t = t,
            appVersion = deviceInfo.appVersion,
            osVersion = deviceInfo.osVersion,
            deviceId = deviceInfo.deviceId,
            deviceModel = deviceInfo.deviceModel,
            userId = getUserId(),
            metadata = metadata,
        )
        http.postJson(
            path = "/api/sdk/crashes",
            body = payload.toJson(),
            onSuccess = { Logger.d("Handled exception reported") },
            onFailure = { e ->
                Logger.w("Failed to report handled exception, queuing", e)
                storage.enqueueCrash(payload.toJson())
            },
        )
    }
}
