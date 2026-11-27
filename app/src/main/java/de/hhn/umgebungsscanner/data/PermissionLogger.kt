package de.hhn.umgebungsscanner.data

import android.content.Context
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Protokolliert jede Interaktion mit einer Permission in die Datei permissions.log
 * im internen Speicher der App. Format und Ereignisse: siehe README, Abschnitt "Permission-Protokoll".
 */
class PermissionLogger(context: Context) {
    companion object {
        private const val FILE_NAME = "permissions.log"
        private const val PERMISSION_PREFIX = "android.permission."
        private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    }

    // Ereignisse im Protokoll, wie in README
    enum class PermissionEvent {
        ANGEFRAGT,
        ERTEILT,
        VERWEIGERT,
        DAUERHAFT_VERWEIGERT,
        EINSTELLUNGEN_GEOEFFNET,
    }

    private val appContext = context.applicationContext
    private val logFile = File(appContext.filesDir, FILE_NAME)

    // TODO (Teil A): Eine Zeile pro Interaktion in permissions.log schreiben und an allen
    //  passenden Stellen im Permission-Ablauf aufrufen.
    fun log(permission: String, event: PermissionEvent) {
        val time = LocalDateTime.now().format(TIME_FORMAT)
        val name = permission.removePrefix(PERMISSION_PREFIX)
        try {
            // appendText hängt an, die Datei wird nie überschrieben
            logFile.appendText("$time | $name | ${event.name}\n")
        } catch (e: IOException) {
            // Kein Drama, log File ist nicht relevant für Betrieb der App
        }
    }


    fun log(permissions: Array<String>, event: PermissionEvent) {
        permissions.forEach { log(it, event) }
    }

}
