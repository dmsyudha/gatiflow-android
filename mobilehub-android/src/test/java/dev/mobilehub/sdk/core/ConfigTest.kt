package dev.mobilehub.sdk.core

import org.junit.Assert.*
import org.junit.Test

class ConfigTest {

    // ── Defaults ───────────────────────────────────────────────────────────

    @Test
    fun `build with token only uses all defaults`() {
        val config = Config.Builder("mhub_token123").build()

        assertEquals("mhub_token123", config.appToken)
        assertEquals("https://app.mobilehub.dev", config.baseUrl)
        assertEquals(50, config.maxCrashQueueSize)
        assertEquals(100, config.maxEventBatchSize)
        assertEquals(30_000L, config.flushIntervalMs)
        assertFalse(config.debugLogging)
        assertEquals(5_000L, config.anrTimeoutMs)
    }

    // ── Custom values ──────────────────────────────────────────────────────

    @Test
    fun `all builder fields are applied correctly`() {
        val config = Config.Builder("tok")
            .baseUrl("https://self-hosted.example.com")
            .maxCrashQueueSize(10)
            .maxEventBatchSize(20)
            .flushIntervalMs(15_000L)
            .debugLogging(true)
            .anrTimeoutMs(3_000L)
            .build()

        assertEquals("https://self-hosted.example.com", config.baseUrl)
        assertEquals(10, config.maxCrashQueueSize)
        assertEquals(20, config.maxEventBatchSize)
        assertEquals(15_000L, config.flushIntervalMs)
        assertTrue(config.debugLogging)
        assertEquals(3_000L, config.anrTimeoutMs)
    }

    @Test
    fun `baseUrl trailing slash is stripped`() {
        val config = Config.Builder("tok").baseUrl("https://example.com/").build()
        assertEquals("https://example.com", config.baseUrl)
    }

    @Test
    fun `baseUrl with multiple trailing slashes is stripped`() {
        val config = Config.Builder("tok").baseUrl("https://example.com///").build()
        assertEquals("https://example.com", config.baseUrl)
    }

    // ── Builder fluency ────────────────────────────────────────────────────

    @Test
    fun `builder methods return the same Builder instance`() {
        val builder = Config.Builder("tok")
        assertSame(builder, builder.baseUrl("https://x.com"))
        assertSame(builder, builder.debugLogging(true))
        assertSame(builder, builder.flushIntervalMs(1000))
        assertSame(builder, builder.maxCrashQueueSize(5))
        assertSame(builder, builder.maxEventBatchSize(5))
        assertSame(builder, builder.anrTimeoutMs(1000))
    }

    @Test
    fun `build can be called multiple times independently`() {
        val builder = Config.Builder("tok").maxCrashQueueSize(7)
        val c1 = builder.build()
        val c2 = builder.maxCrashQueueSize(14).build()
        assertEquals(7, c1.maxCrashQueueSize)
        assertEquals(14, c2.maxCrashQueueSize)
    }

    // ── Validation ─────────────────────────────────────────────────────────

    @Test(expected = IllegalArgumentException::class)
    fun `blank appToken throws`() {
        Config.Builder("   ").build()
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty appToken throws`() {
        Config.Builder("").build()
    }

    @Test(expected = IllegalArgumentException::class)
    fun `baseUrl without http scheme throws`() {
        Config.Builder("tok").baseUrl("ftp://example.com").build()
    }

    @Test
    fun `https baseUrl is accepted`() {
        val config = Config.Builder("tok").baseUrl("https://example.com").build()
        assertEquals("https://example.com", config.baseUrl)
    }

    @Test
    fun `http baseUrl is accepted`() {
        val config = Config.Builder("tok").baseUrl("http://localhost:3000").build()
        assertEquals("http://localhost:3000", config.baseUrl)
    }
}
