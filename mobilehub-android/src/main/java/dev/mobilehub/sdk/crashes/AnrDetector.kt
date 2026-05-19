package dev.mobilehub.sdk.crashes

import android.os.Handler
import android.os.Looper
import dev.mobilehub.sdk.core.Logger
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Detects Application Not Responding (ANR) conditions by posting a heartbeat
 * to the main thread on a fixed interval. If the main thread doesn't respond
 * within [timeoutMs], the current main-thread stack trace is captured and
 * reported as a handled exception.
 */
internal class AnrDetector(
    private val timeoutMs: Long,
    private val onAnrDetected: (Throwable) -> Unit,
    // Injectable for unit tests; defaults to the real main-thread handler in production
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
) {
    private val scheduler = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "mobilehub-anr-watchdog").also { it.isDaemon = true }
    }
    private val ticker = AtomicLong(0L)
    private val running = AtomicBoolean(false)
    private var future: ScheduledFuture<*>? = null

    fun start() {
        if (!running.compareAndSet(false, true)) return
        scheduleHeartbeat()
        future = scheduler.scheduleAtFixedRate(::checkHeartbeat, timeoutMs, timeoutMs / 2, TimeUnit.MILLISECONDS)
        Logger.d("AnrDetector started (timeout=${timeoutMs}ms)")
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        future?.cancel(false)
        future = null
        Logger.d("AnrDetector stopped")
    }

    private fun scheduleHeartbeat() {
        val expected = System.currentTimeMillis() + timeoutMs
        ticker.set(expected)
        mainHandler.postDelayed({ ticker.set(0L) }, timeoutMs)
    }

    private fun checkHeartbeat() {
        val deadline = ticker.get()
        if (deadline == 0L) {
            scheduleHeartbeat()
            return
        }
        if (System.currentTimeMillis() > deadline) {
            captureAnr()
            // Reset so we don't fire repeatedly for the same ANR
            ticker.set(0L)
            scheduleHeartbeat()
        }
    }

    private fun captureAnr() {
        val mainThread = Looper.getMainLooper().thread
        val trace = mainThread.stackTrace
        val stackString = trace.joinToString("\n\tat ") { it.toString() }
        val anrMessage = "ANR detected — main thread blocked for >${timeoutMs}ms"
        val anrException = AnrException("$anrMessage\n\tat $stackString")
        Logger.w(anrMessage)
        onAnrDetected(anrException)
    }
}

internal class AnrException(message: String) : RuntimeException(message)
