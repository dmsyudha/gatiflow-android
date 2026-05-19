package dev.mobilehub.sdk.fakes

import android.content.Context
import io.mockk.every
import io.mockk.mockk

/**
 * Returns a MockK Context pre-wired to serve FakeSharedPreferences instances.
 * One FakeSharedPreferences is created per name, matching the real Android behaviour.
 */
fun fakeContext(): Context {
    val prefsMap = mutableMapOf<String, FakeSharedPreferences>()
    val ctx = mockk<Context>(relaxed = true)
    every { ctx.getSharedPreferences(any(), any()) } answers {
        val name = firstArg<String>()
        prefsMap.getOrPut(name) { FakeSharedPreferences() }
    }
    every { ctx.packageName } returns "dev.mobilehub.sdk.test"
    return ctx
}
