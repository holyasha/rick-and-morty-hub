package com.example.rick_and_morty_hub

import android.util.Log

/** Единая точка логирования экранов и ключевых операций приложения. */
object AppLogger {
    private const val SCREEN_TAG = "RMH_SCREEN"
    private const val FUNCTION_TAG = "RMH_FUNCTION"

    fun screen(screenName: String, event: String) {
        Log.d(SCREEN_TAG, "$screenName: $event")
    }

    fun start(functionName: String, details: String? = null) {
        Log.d(FUNCTION_TAG, buildString {
            append("START ")
            append(functionName)
            if (!details.isNullOrBlank()) append(" | ").append(details)
        })
    }

    fun success(functionName: String, details: String? = null) {
        Log.i(FUNCTION_TAG, buildString {
            append("SUCCESS ")
            append(functionName)
            if (!details.isNullOrBlank()) append(" | ").append(details)
        })
    }

    fun error(functionName: String, throwable: Throwable) {
        Log.e(FUNCTION_TAG, "ERROR $functionName: ${throwable.localizedMessage ?: throwable.javaClass.simpleName}", throwable)
    }
}
