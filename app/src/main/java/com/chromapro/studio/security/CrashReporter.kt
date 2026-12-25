package com.chromapro.studio.security

import android.content.Context
import android.os.Build
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Global Crash Catcher (Black Box).
 *
 * Captures any uncaught exception synchronously with SharedPreferences.commit() before
 * process termination, then surfaces the exact stacktrace on the next app launch with
 * Copy Error / Clear actions so real-device crashes can be diagnosed without ADB.
 */
object CrashReporter {

    private const val PREFS_NAME = "chroma_pro_crash_blackbox"
    private const val KEY_LAST_CRASH_LOG = "last_crash_log"

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
                val stackTrace = Log.getStackTraceString(throwable)
                val report = buildString {
                    appendLine("=== H CONVERTER CRASH REPORT ===")
                    appendLine("Time: $timestamp")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})")
                    appendLine("Thread: ${thread.name}")
                    appendLine("Exception: ${throwable.javaClass.name}: ${throwable.message ?: "(none)"}")
                    appendLine()
                    append(stackTrace)
                }
                // Must use commit() (synchronous) because the process is terminating immediately
                appContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LAST_CRASH_LOG, report.take(12_000))
                    .commit()
            } catch (_: Throwable) {
                // Never throw inside the crash handler itself
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun getLastCrashLog(context: Context): String? {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_CRASH_LOG, null)
            ?.takeIf { it.isNotBlank() }
    }

    fun clearLastCrashLog(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_LAST_CRASH_LOG)
            .apply()
    }
}
