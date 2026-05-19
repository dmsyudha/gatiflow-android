package dev.mobilehub.sdk.services

import io.mockk.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ServiceRegistryTest {

    private lateinit var registry: ServiceRegistry

    @Before
    fun setUp() {
        registry = ServiceRegistry()
    }

    // ── register ───────────────────────────────────────────────────────────

    @Test
    fun `register accepts services before start`() {
        val service = mockk<MobileHubService>(relaxed = true)
        registry.register(service) // should not throw
    }

    @Test(expected = IllegalStateException::class)
    fun `register after start throws`() {
        registry.start()
        registry.register(mockk()) // must throw
    }

    // ── start ──────────────────────────────────────────────────────────────

    @Test
    fun `start calls onStart on all registered services`() {
        val s1 = mockk<MobileHubService>(relaxed = true)
        val s2 = mockk<MobileHubService>(relaxed = true)
        registry.register(s1)
        registry.register(s2)

        registry.start()

        verify(exactly = 1) { s1.onStart() }
        verify(exactly = 1) { s2.onStart() }
    }

    @Test(expected = IllegalStateException::class)
    fun `start twice throws`() {
        registry.start()
        registry.start()
    }

    @Test
    fun `start with no services does not throw`() {
        registry.start() // should be fine
    }

    // ── stop ───────────────────────────────────────────────────────────────

    @Test
    fun `stop calls onStop on all services in reverse registration order`() {
        val callOrder = mutableListOf<String>()
        val s1 = object : MobileHubService() { override fun onStop() { callOrder.add("s1") } }
        val s2 = object : MobileHubService() { override fun onStop() { callOrder.add("s2") } }
        val s3 = object : MobileHubService() { override fun onStop() { callOrder.add("s3") } }

        registry.register(s1)
        registry.register(s2)
        registry.register(s3)
        registry.start()
        registry.stop()

        assertEquals(listOf("s3", "s2", "s1"), callOrder)
    }

    @Test
    fun `stop without start does not throw`() {
        registry.register(mockk(relaxed = true))
        registry.stop() // should be fine — never started
    }

    @Test
    fun `stop resets started flag so registry can be restarted`() {
        registry.start()
        registry.stop()
        registry.start() // should not throw
    }

    // ── error isolation ────────────────────────────────────────────────────

    @Test
    fun `exception in one onStart does not prevent others from starting`() {
        val good = mockk<MobileHubService>(relaxed = true)
        val bad = mockk<MobileHubService>(relaxed = true)
        every { bad.onStart() } throws RuntimeException("boom")

        registry.register(bad)
        registry.register(good)

        registry.start() // should not propagate the exception

        verify(exactly = 1) { good.onStart() }
    }

    @Test
    fun `exception in one onStop does not prevent others from stopping`() {
        val good = mockk<MobileHubService>(relaxed = true)
        val bad = mockk<MobileHubService>(relaxed = true)
        every { bad.onStop() } throws RuntimeException("boom")

        registry.register(good)
        registry.register(bad)
        registry.start()
        registry.stop() // should not propagate the exception

        verify(exactly = 1) { good.onStop() }
    }

    // ── get ────────────────────────────────────────────────────────────────

    @Test
    fun `get returns service by exact type`() {
        val service = object : MobileHubService() {}
        registry.register(service)

        val result = registry.get(service::class.java)
        assertSame(service, result)
    }

    @Test
    fun `get returns null when service type is not registered`() {
        registry.start()
        val result = registry.get(MobileHubService::class.java)
        assertNull(result)
    }

    @Test
    fun `get returns first matching service when multiple of same type exist`() {
        val first = object : MobileHubService() {}
        val second = object : MobileHubService() {}
        registry.register(first)
        registry.register(second)

        // Both are the same anonymous class — get should return the first one
        assertSame(first, registry.get(first::class.java))
    }

    @Test
    fun `get distinguishes between different service types`() {
        class ServiceA : MobileHubService()
        class ServiceB : MobileHubService()

        val a = ServiceA()
        val b = ServiceB()
        registry.register(a)
        registry.register(b)

        assertSame(a, registry.get(ServiceA::class.java))
        assertSame(b, registry.get(ServiceB::class.java))
    }
}
