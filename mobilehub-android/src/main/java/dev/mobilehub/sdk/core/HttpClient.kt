package dev.mobilehub.sdk.core

import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

class HttpClient(private val config: Config) {

    private val JSON = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun postJson(path: String, body: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
        val request = Request.Builder()
            .url("${config.baseUrl}$path")
            .header("x-app-token", config.appToken)
            .header("Content-Type", "application/json")
            .header("User-Agent", "MobileHub-Android/${BuildInfo.VERSION}")
            .post(body.toRequestBody(JSON))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: okhttp3.Call, e: IOException) {
                Logger.w("HTTP request failed: $path", e)
                onFailure(e)
            }

            override fun onResponse(call: okhttp3.Call, response: Response) {
                response.use {
                    if (response.isSuccessful) {
                        Logger.d("HTTP success: $path")
                        onSuccess()
                    } else {
                        val msg = "HTTP ${response.code} from $path"
                        Logger.w(msg)
                        onFailure(IOException(msg))
                    }
                }
            }
        })
    }

    fun shutdown() = client.dispatcher.executorService.shutdown()
}

internal object BuildInfo {
    const val VERSION = "1.0.0"
}
