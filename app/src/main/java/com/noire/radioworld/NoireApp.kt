package com.noire.radioworld

import android.app.Application
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NoireApp : Application() {

    override fun onCreate() {
        super.onCreate()

        val previous = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val dir = getExternalFilesDir(null) ?: filesDir
                val file = File(dir, "noire_crash.txt")
                val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                    .format(Date())
                file.appendText(
                    "\n=== $time ===\n" +
                        "Thread: ${thread.name}\n" +
                        error.stackTraceToString() +
                        "\n"
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }
}
