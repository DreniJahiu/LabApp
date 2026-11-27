package de.hhn.umgebungsscanner.scanner

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat


/** Ist das Recht aktuell erteilt? */
fun Context.isGranted(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/**
 * Wurde das Recht dauerhaft verweigert? Erst im Callback NACH dem Dialog aufrufen.
 */
fun Activity?.isPermanentlyDenied(vararg permissions: String): Boolean {
    // TODO (Teil A): mit shouldShowRequestPermissionRationale() unterscheiden,
    //  ob "nur" verweigert oder dauerhaft verweigert wurde.
    val activity = this ?: return false
    val denied = permissions.filterNot { activity.isGranted(it) }
    return denied.isNotEmpty() &&
            denied.none { ActivityCompat.shouldShowRequestPermissionRationale(activity, it) }
}

/** Öffnet die Einstellungsseite dieser App (dort kann der Nutzer Rechte selbst erteilen). */
fun Context.openAppSettings() {
    // TODO (Teil A): Intent auf die App-Einstellungen starten
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null),
    )
    startSafely(intent)
}

/** Öffnet die Standort-Einstellungen des Systems (für den Fall "GPS aus"). */
fun Context.openLocationSettings() {
    // TODO (Teil A): Intent auf die Standort-Einstellungen starten
    startSafely(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
}

fun Context.hasCameraHardware(): Boolean =
    packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)


private fun Context.startSafely(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {

    }
}