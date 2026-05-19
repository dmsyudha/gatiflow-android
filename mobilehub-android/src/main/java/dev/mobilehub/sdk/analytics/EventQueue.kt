package dev.mobilehub.sdk.analytics

import dev.mobilehub.sdk.core.HttpClient
import dev.mobilehub.sdk.core.Logger
import dev.mobilehub.sdk.core.SessionManager
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Thread-safe in-memory event buffer. Flushes to the API when:
 *  - batch size reaches [maxBatchSize]
 *  - flush interval elapses
 *  - [flush] is called explicitly (e.g. on session end)
 */
internal class EventQueue(
    private val http: HttpClient,
    private val sessionManager: SessionManager,
    private val maxBatchSize: Int,
    private val flushIntervalMs: Long,
) {
    private val buffer = CopyOnWriteArrayList<EventPayload>()
    private val scheduler = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "mobilehub-event-flush").also { it.isDaemon = true }
    }
    private var flushFuture: ScheduledFuture<*>? = null

    fun start() {
        flushFuture = scheduler.scheduleAtFixedRate(
            ::flush,
            flushIntervalMs,
            flushIntervalMs,
            TimeUnit.MILLISECONDS,
        )
    }

    fun stop() {
        flushFuture?.cancel(false)
        flush()
    }

    fun enqueue(event: EventPayload) {
        buffer.add(event)
        if (buffer.size >= maxBatchSize) flush()
    }

    fun flush() {
        if (buffer.isEmpty()) return
        // Snapshot and clear atomically
        val batch = ArrayList<EventPayload>(buffer)
        buffer.removeAll(batch.toSet())
        if (batch.isEmpty()) return

        Logger.d("Flushing ${batch.size} event(s)")
        val session = sessionManager.buildSessionPayload()
        val body = EventSerializer.toRequestBody(batch, session)

        http.postJson(
            path = "/api/sdk/events",
            body = body,
            onSuccess = { Logger.d("Events flushed: ${batch.size}") },
            onFailure = { e ->
                Logger.w("Failed to flush events", e)
                // Re-queue — accept potential duplicates on repeated failures
                buffer.addAll(0, batch)
            },
        )
    }
}
