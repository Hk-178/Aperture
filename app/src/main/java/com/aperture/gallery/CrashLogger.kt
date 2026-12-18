package com.aperture.gallery

import android.app.Application
import android.os.Build
import android.util.Log
import java.io.File

object ScreenTracker {
    @Volatile
    var current: String = "startup"
}

class ApertureApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val report = buildString {
                    append("Android SDK: ").append(Build.VERSION.SDK_INT).append('\n')
                    append("Device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n')
                    append("Screen: ").append(ScreenTracker.current).append('\n')
                    append("App: ").append(packageName).append('\n')
                    append("Time: ").append(System.currentTimeMillis()).append('\n')
                    append("Message: ").append(throwable.message).append("\n\n")
                    append(Log.getStackTraceString(throwable))
                }
                File(filesDir, CRASH_FILE).writeText(report)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        const val CRASH_FILE = "last_crash.txt"

        fun readAndDeleteCrash(context: android.content.Context): String? {
            val file = File(context.filesDir, CRASH_FILE)
            if (!file.exists()) return null
            val text = runCatching { file.readText() }.getOrNull()
            runCatching { file.delete() }
            return text?.takeIf { it.isNotBlank() }
        }
    }
}


object CrashLogger {
    fun log(context: android.content.Context, tag: String, t: Throwable) {
        runCatching {
            android.util.Log.e("ApertureCrash", "$tag: ${t.message}", t)
            val file = java.io.File(context.filesDir, "crash.log")
            file.appendText("${java.time.Instant.now()} $tag: ${t.stackTraceToString()}\n\n")
        }
    }
}
