package com.example.myapplication.core.util

import android.util.Log

object Logger {
    var isDebug: Boolean = true // Ideally configured from BuildConfig.DEBUG

    fun d(tag: String, message: String) {
        if (isDebug) {
            Log.d(tag, message)
        }
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (isDebug) {
            Log.e(tag, message, throwable)
        }
    }

    fun w(tag: String, message: String) {
        if (isDebug) {
            Log.w(tag, message)
        }
    }

    fun i(tag: String, message: String) {
        if (isDebug) {
            Log.i(tag, message)
        }
    }
}
