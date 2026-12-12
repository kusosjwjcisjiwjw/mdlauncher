package ru.example.mdlauncher

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Журнал событий, ошибок и сбоев в файле logs.txt во внутренней памяти приложения.
 * Никуда ничего не отправляется: файл можно открыть в настройках и отправить вручную.
 */
object AppLog {
    private const val FILE_NAME = "logs.txt"
    private const val MAX_BYTES = 256 * 1024L

    @Volatile
    private var file: File? = null

    fun init(context: Context) {
        file = File(context.filesDir, FILE_NAME)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            write("СБОЙ", "поток ${thread.name}", error)
            previous?.uncaughtException(thread, error)
        }
        i("запуск: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    }

    fun i(message: String) {
        write("INFO", message, null)
    }

    fun e(message: String, error: Throwable? = null) {
        write("ОШИБКА", message, error)
    }

    fun read(): String = file?.takeIf { it.exists() }?.readText().orEmpty()

    fun clear() {
        file?.delete()
    }

    @Synchronized
    private fun write(level: String, message: String, error: Throwable?) {
        val f = file ?: return
        try {
            if (f.exists() && f.length() > MAX_BYTES) {
                val keep = f.readText().takeLast((MAX_BYTES / 2).toInt())
                f.writeText("...старые записи удалены...\n$keep")
            }
            val stamp = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.US).format(Date())
            val text = buildString {
                append("[").append(stamp).append("] ").append(level).append(" ").append(message).append("\n")
                if (error != null) append(error.stackTraceToString())
            }
            f.appendText(text)
        } catch (ignored: Exception) {
            // журнал не должен сам ронять приложение
        }
    }
}
