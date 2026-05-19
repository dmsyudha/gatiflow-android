package dev.mobilehub.example

import android.app.Application
import dev.mobilehub.sdk.MobileHub
import dev.mobilehub.sdk.analytics.Analytics
import dev.mobilehub.sdk.core.Config
import dev.mobilehub.sdk.crashes.Crashes

class ExampleApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        val config = Config.Builder(appToken = "mhub_c7b5d22e9b817c431c1898c88ef63489f0cb159b03860b5a7990bcdcdc7c33db")
            .baseUrl("http://10.0.2.2:3000")   // 10.0.2.2 = host machine from Android emulator
            .debugLogging(BuildConfig.DEBUG)
            .flushIntervalMs(15_000)
            .build()

        MobileHub.start(
            app = this,
            config = config,
            services = listOf(Crashes::class.java, Analytics::class.java),
        )

        // Associate a demo user; replace with your real auth flow
        MobileHub.setUserId("user_demo_42")
    }
}
