package dev.mobilehub.sdk.core

import android.util.Log

internal object Logger {
    private const val TAG = "MobileHub"
    internal var debugEnabled = false

    fun d(msg: String) {
        if (debugEnabled) Log.d(TAG, msg)
    }

    fun i(msg: String) = Log.i(TAG, msg)

    fun w(msg: String, t: Throwable? = null) {
        if (t != null) Log.w(TAG, msg, t) else Log.w(TAG, msg)
    }

    fun e(msg: String, t: Throwable? = null) {
        if (t != null) Log.e(TAG, msg, t) else Log.e(TAG, msg)
    }
}
