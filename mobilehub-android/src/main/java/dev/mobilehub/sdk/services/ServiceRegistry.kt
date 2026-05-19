package dev.mobilehub.sdk.services

import dev.mobilehub.sdk.core.Logger

internal class ServiceRegistry {

    private val services = mutableListOf<MobileHubService>()
    private var started = false

    fun register(service: MobileHubService) {
        check(!started) { "Cannot register services after start()" }
        services.add(service)
    }

    fun start() {
        check(!started) { "ServiceRegistry already started" }
        started = true
        services.forEach { service ->
            try {
                service.onStart()
            } catch (e: Exception) {
                Logger.e("Service ${service::class.simpleName} failed to start", e)
            }
        }
    }

    fun stop() {
        services.reversed().forEach { service ->
            try {
                service.onStop()
            } catch (e: Exception) {
                Logger.e("Service ${service::class.simpleName} failed to stop", e)
            }
        }
        started = false
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : MobileHubService> get(type: Class<T>): T? =
        services.firstOrNull { type.isInstance(it) } as T?
}
