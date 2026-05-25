package dev.gatiflow.example

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import dev.gatiflow.example.databinding.ActivityMainBinding
import dev.gatiflow.sdk.GatiFlow

// NOTE: To enable push in a real app:
// 1. Add `com.google.firebase:firebase-messaging` to app/build.gradle.kts.
// 2. Place google-services.json in the app/ folder.
// 3. Create a FirebaseMessagingService subclass that calls GatiFlow.push?.registerToken(token).
// 4. Include PushService::class.java in GatiFlow.start(..., services = [..., PushService::class.java]).
// See sdk/android/README.md for full instructions.

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnTrackEvent.setOnClickListener {
            GatiFlow.analytics?.trackEvent(
                name = "button_tapped",
                properties = mapOf(
                    "screen" to "main",
                    "button" to "track_event",
                    "timestamp" to System.currentTimeMillis(),
                ),
            )
            appendLog("✓ Tracked event: button_tapped")
        }

        binding.btnPurchase.setOnClickListener {
            GatiFlow.analytics?.trackEvent(
                name = "purchase_completed",
                properties = mapOf(
                    "item_id" to "pro_monthly",
                    "price_usd" to 9.99,
                    "currency" to "USD",
                ),
            )
            appendLog("✓ Tracked event: purchase_completed  { item_id: pro_monthly }")
        }

        binding.btnReportError.setOnClickListener {
            val err = RuntimeException("Simulated handled exception from example app")
            GatiFlow.crashes?.trackError(
                err,
                metadata = mapOf(
                    "screen" to "main",
                    "action" to "demo_button",
                ),
            )
            appendLog("✓ Reported handled error: ${err.message}")
        }

        binding.btnFlush.setOnClickListener {
            GatiFlow.analytics?.flush()
            appendLog("✓ Analytics queue flushed")
        }

        binding.btnToggleAnalytics.setOnClickListener {
            val analytics = GatiFlow.analytics ?: return@setOnClickListener
            val nowEnabled = binding.btnToggleAnalytics.text.contains("Disable")
            analytics.setEnabled(!nowEnabled)
            binding.btnToggleAnalytics.text = if (nowEnabled) "Enable Analytics" else "Disable Analytics"
            appendLog(if (nowEnabled) "Analytics disabled" else "Analytics re-enabled")
        }

        // ── Push notifications ────────────────────────────────────────────
        // In a real app replace the demo token with the FCM token from:
        //   FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
        //       GatiFlow.push?.registerToken(token)
        //   }
        binding.btnRegisterPush.setOnClickListener {
            val demoToken = "demo_fcm_token_${System.currentTimeMillis()}"
            GatiFlow.push?.registerToken(demoToken)
            appendLog("✓ Push token registered (demo — replace with real FCM token)")
        }

        binding.btnUnregisterPush.setOnClickListener {
            // In a real app pass the actual stored FCM token
            GatiFlow.push?.unregisterToken("demo_fcm_token")
            appendLog("✓ Push token unregistered")
        }

        appendLog("SDK started — user: user_demo_42")
        appendLog("Base URL: http://10.0.2.2:8080  (localhost on emulator)")
    }

    private fun appendLog(message: String) {
        val current = binding.tvLog.text.toString()
        val newLine = "• $message\n"
        binding.tvLog.text = if (current.isEmpty()) newLine else "$newLine$current"
    }
}
