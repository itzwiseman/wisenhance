package com.wisenhance.app.core

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Keeps a rolling log next to the app data so a bad run can be inspected later. */
object CrashLog {

    private const val FILE_NAME = "wisenhance.log"
    private const val MAX_BYTES = 256L * 1024L

    fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { write(app, thread, throwable) }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun log(context: Context, tag: String, message: String, throwable: Throwable? = null) {
        val detail = throwable?.let { "\n" + stack(it) }.orEmpty()
        append(context, "${stamp()} [$tag] $message$detail")
    }

    private fun write(context: Context, thread: Thread, throwable: Throwable) {
        append(
            context,
            "${stamp()} [crash] thread=${thread.name}\n${stack(throwable)}",
        )
    }

    private fun append(context: Context, text: String) {
        val file = file(context)
        if (file.exists() && file.length() > MAX_BYTES) file.delete()
        file.appendText(text + "\n")
    }

    private fun stack(throwable: Throwable): String {
        val writer = StringWriter()
        throwable.printStackTrace(PrintWriter(writer))
        return writer.toString()
    }

    private fun stamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
}
