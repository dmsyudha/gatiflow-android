package dev.gatiflow.sdk.push

import android.app.Application
import dev.gatiflow.sdk.core.Config
import dev.gatiflow.sdk.core.DeviceInfo
import dev.gatiflow.sdk.core.HttpClient
import dev.gatiflow.sdk.core.Logger
import dev.gatiflow.sdk.core.StorageManager
import dev.gatiflow.sdk.services.GatiFlowService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * GatiFlow push notification service.
 *
 * Handles registering FCM device tokens with the GatiFlow backend so that
 * push campaigns sent from the dashboard are delivered to this device.
 *
 * ## Setup
 *
 * 1. Add Firebase to your project (see https://firebase.google.com/docs/android/setup).
 * 2. In your `FirebaseMessagingService.onNewToken`, pass the token to GatiFlow:
 *    ```kotlin
 *    override fun onNewToken(token: String) {
 *        GatiFlow.push?.registerToken(token)
 *    }
 *    ```
 * 3. On first launch, retrieve the current token and register it:
 *    ```kotlin
 *    FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
 *        GatiFlow.push?.registerToken(token)
 *    }
 *    ```
 * 4. Include `PushService` in the services list:
 *    ```kotlin
 *    GatiFlow.start(this, listOf(Crashes::class.java, Analytics::class.java, PushService::class.java))
 *    ```
 */
class PushService : GatiFlowService() {

    private lateinit var config: Config
    private lateinit var deviceInfo: DeviceInfo
    private lateinit var storage: StorageManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate(
        app: Application,
        config: Config,
        deviceInfo: DeviceInfo,
        storage: StorageManager,
        http: HttpClient,
    ) {
        this.config = config
        this.deviceInfo = deviceInfo
        this.storage = storage
    }

    /**
     * Register (or refresh) an FCM token with the GatiFlow backend.
     *
     * Call this from `FirebaseMessagingService.onNewToken` and also once
     * on app startup to ensure the token is always up to date.
     *
     * This is safe to call from any thread — the network request runs on
     * an IO coroutine in the background.
     */
    fun registerToken(token: String) {
        if (token.isBlank()) return
        scope.launch {
            try {
                val body = JSONObject().apply {
                    put("token", token)
                    put("platform", "ANDROID")
                    put("deviceId", deviceInfo.deviceId)
                    storage.getUserId()?.let { put("userId", it) }
                }.toString()

                val url = URL("${config.baseUrl}/api/sdk/push/register")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("x-app-token", config.appToken)
                    doOutput = true
                    connectTimeout = 10_000
                    readTimeout = 10_000
                }

                OutputStreamWriter(conn.outputStream).use { it.write(body) }
                val code = conn.responseCode
                if (code == 200) {
                    Logger.d("PushService", "Token registered successfully")
                } else {
                    Logger.w("PushService", "Token registration failed: HTTP $code")
                }
                conn.disconnect()
            } catch (e: Exception) {
                Logger.e("PushService", "Failed to register push token", e)
            }
        }
    }

    /**
     * Unregister the push token — call this when the user opts out of
     * notifications or when they sign out.
     */
    fun unregisterToken(token: String) {
        if (token.isBlank()) return
        scope.launch {
            try {
                val body = JSONObject().apply { put("token", token) }.toString()

                val url = URL("${config.baseUrl}/api/sdk/push/register")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "DELETE"
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("x-app-token", config.appToken)
                    doOutput = true
                    connectTimeout = 10_000
                    readTimeout = 10_000
                }

                OutputStreamWriter(conn.outputStream).use { it.write(body) }
                conn.responseCode // consume response
                conn.disconnect()
                Logger.d("PushService", "Token unregistered")
            } catch (e: Exception) {
                Logger.e("PushService", "Failed to unregister push token", e)
            }
        }
    }
}
