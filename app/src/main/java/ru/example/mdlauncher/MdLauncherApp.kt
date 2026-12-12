package ru.example.mdlauncher

import android.app.Application

class MdLauncherApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Журнал включаем раньше всего, чтобы поймать сбои при запуске.
        AppLog.init(this)
    }
}
