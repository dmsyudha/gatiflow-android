package dev.mobilehub.sdk

import android.app.Application
import dev.mobilehub.sdk.analytics.Analytics
import dev.mobilehub.sdk.core.Config
import dev.mobilehub.sdk.core.DeviceInfo
import dev.mobilehub.sdk.core.HttpClient
import dev.mobilehub.sdk.core.Logger
import dev.mobilehub.sdk.core.SessionManager
import dev.mobilehub.sdk.core.StorageManager
import dev.mobilehub.sdk.crashes.Crashes
import dev.mobilehub.sdk.services.MobileHubService
import dev.mobilehub.sdk.services.ServiceRegistry

/**
 * Main entry point for the MobileHub SDK.
 *
 * ## Minimal setup (Application.onCreate):
 * ```kotlin
 * MobileHub.start(
 *     app = this,
 *     appToken = "mhub_xxxxxxxxxxxxxxxxxxxxxxxx",
 *     services = listOf(Crashes::class.java, Analytics::class.java),
 * )
 * ```
 *
 * ## Advanced setup with custom config:
 * ```kotlin
 * val config = Config.Builder(appToken = "mhub_xxxxx")
 *     .debugLogging(BuildConfig.DEBUG)
 *     .flushIntervalMs(15_000)
 *     .build()
 *
 * MobileHub.start(this, config, listOf(Crashes::class.java, Analytics::class.java))
 * ```
 */
object MobileHub {

    private var initialized = false
    private lateinit var config: Config
    private lateinit var deviceInfo: DeviceInfo
    private lateinit var storage: StorageManager
    private lateinit var http: HttpClient
    private lateinit var sessionManager: SessionManager
    private val registry = ServiceRegistry()

    // ── Initialization ─────────────────────────────────────────────────────

    @JvmStatic
    fun start(
        app: Application,
        appToken: String,
        services: List<Class<out MobileHubService>>,
    ) = start(app, Config.Builder(appToken).build(), services)

    @JvmStatic
    fun start(
        app: Application,
        config: Config,
        services: List<Class<out MobileHubService>>,
    ) {
        if (initialized) {
            Logger.w("MobileHub.start() called more than once — ignoring")
            return
        }

        Logger.debugEnabled = config.debugLogging

        this.config = config
        deviceInfo = DeviceInfo(app)
        storage = StorageManager(app)
        http = HttpClient(config)

        // Instantiate and wire up all requested services
        val instances = services.mapNotNull { clazz ->
            try {
                clazz.getDeclaredConstructor().newInstance()
            } catch (e: Exception) {
                Logger.e("Failed to instantiate service ${clazz.simpleName}", e)
                null
            }
        }

        instances.forEach { service ->
            service.onCreate(app, config, deviceInfo, storage, http)
            registry.register(service)
        }

        // Wire Analytics queue now that all services exist
        registry.get(Analytics::class.java)?.let { analytics ->
            sessionManager = buildSessionManager(app, analytics)
            analytics.initQueue(http, sessionManager, config)
        } ?: run {
            sessionManager = buildSessionManager(app, analyticsService = null)
        }

        sessionManager.register()
        registry.start()
        initialized = true

        Logger.i("MobileHub SDK started — services: ${instances.map { it::class.simpleName }}")
    }

    // ── Service accessors ──────────────────────────────────────────────────

    /** Access the [Crashes] service to report handled exceptions. */
    @JvmStatic
    val crashes: Crashes?
        get() = requireInit { registry.get(Crashes::class.java) }

    /** Access the [Analytics] service to track custom events. */
    @JvmStatic
    val analytics: Analytics?
        get() = requireInit { registry.get(Analytics::class.java) }

    // ── Identity ───────────────────────────────────────────────────────────

    /**
     * Associate a user identity with all subsequent crashes and events.
     * Pass null to clear the identity.
     */
    @JvmStatic
    fun setUserId(userId: String?) {
        requireInit {
            if (userId != null) storage.saveUserId(userId)
            else storage.clearUserId()
        }
    }

    // ── Lifecycle ──────────────────────────────────────────────────────────

    /** Stop all services and release resources. Useful for testing. */
    @JvmStatic
    fun stop() {
        if (!initialized) return
        sessionManager.unregister()
        registry.stop()
        http.shutdown()
        initialized = false
        Logger.i("MobileHub SDK stopped")
    }

    // ── Internals ──────────────────────────────────────────────────────────

    private fun buildSessionManager(
        app: Application,
        analyticsService: Analytics?,
    ) = SessionManager(
        app = app,
        deviceInfo = deviceInfo,
        storage = storage,
        onSessionStart = { sessionId ->
            Logger.d("Session started: $sessionId")
        },
        onSessionEnd = { sessionId ->
            Logger.d("Session ended: $sessionId")
            analyticsService?.flush()
        },
    )

    private inline fun <T> requireInit(block: () -> T): T? {
        if (!initialized) {
            Logger.w("MobileHub is not initialized. Call MobileHub.start() first.")
            return null
        }
        return block()
    }
}
