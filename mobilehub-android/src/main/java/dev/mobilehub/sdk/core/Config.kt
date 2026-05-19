package dev.mobilehub.sdk.core

/**
 * Immutable SDK configuration. Build via [Config.Builder].
 */
class Config private constructor(
    val appToken: String,
    val baseUrl: String,
    val maxCrashQueueSize: Int,
    val maxEventBatchSize: Int,
    val flushIntervalMs: Long,
    val debugLogging: Boolean,
    val anrTimeoutMs: Long,
) {
    class Builder(private val appToken: String) {
        private var baseUrl: String = "https://app.mobilehub.dev"
        private var maxCrashQueueSize: Int = 50
        private var maxEventBatchSize: Int = 100
        private var flushIntervalMs: Long = 30_000L
        private var debugLogging: Boolean = false
        private var anrTimeoutMs: Long = 5_000L

        fun baseUrl(url: String) = apply { baseUrl = url.trimEnd('/') }
        fun maxCrashQueueSize(n: Int) = apply { maxCrashQueueSize = n }
        fun maxEventBatchSize(n: Int) = apply { maxEventBatchSize = n }
        fun flushIntervalMs(ms: Long) = apply { flushIntervalMs = ms }
        fun debugLogging(enabled: Boolean) = apply { debugLogging = enabled }
        fun anrTimeoutMs(ms: Long) = apply { anrTimeoutMs = ms }

        fun build(): Config {
            require(appToken.isNotBlank()) { "appToken must not be blank" }
            require(baseUrl.startsWith("http")) { "baseUrl must start with http(s)" }
            return Config(
                appToken = appToken,
                baseUrl = baseUrl,
                maxCrashQueueSize = maxCrashQueueSize,
                maxEventBatchSize = maxEventBatchSize,
                flushIntervalMs = flushIntervalMs,
                debugLogging = debugLogging,
                anrTimeoutMs = anrTimeoutMs,
            )
        }
    }
}
