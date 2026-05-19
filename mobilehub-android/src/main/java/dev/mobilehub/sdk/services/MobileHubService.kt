package dev.mobilehub.sdk.services

import android.app.Application
import dev.mobilehub.sdk.core.Config
import dev.mobilehub.sdk.core.DeviceInfo
import dev.mobilehub.sdk.core.HttpClient
import dev.mobilehub.sdk.core.StorageManager

/**
 * Base class for all MobileHub services. Each service controls its own lifecycle
 * and is responsible for a distinct feature area (crashes, analytics, etc.).
 *
 * To create a custom service, extend this class and pass it to [MobileHub.start].
 */
abstract class MobileHubService {

    /**
     * Called once when the SDK initializes. Inject your dependencies here.
     * At this point the service is not yet active.
     */
    open fun onCreate(
        app: Application,
        config: Config,
        deviceInfo: DeviceInfo,
        storage: StorageManager,
        http: HttpClient,
    ) = Unit

    /** Called when the service should begin its work (register handlers, start timers, etc.). */
    open fun onStart() = Unit

    /** Called when the service should stop all active work and release resources. */
    open fun onStop() = Unit
}
