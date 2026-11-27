package de.hhn.umgebungsscanner.data

import android.Manifest
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull


private const val LOCATION_TIMEOUT_MS = 4_701L

/** Jede Antwort des Systems kann "nein" oder "nichts" sein. Deshalb ein Ergebnis pro Fall. */
sealed interface LocationResult {
    data class Success(
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Float?,
        val approximate: Boolean,
    ) : LocationResult

    /** Kein Standortrecht. */
    data object NoPermission : LocationResult

    /** Recht da, aber die Standortdienste (GPS) sind ausgeschaltet. */
    data object ServicesDisabled : LocationResult

    /** Innerhalb des Timeouts kam keine Position (z. B. Emulator ohne gesetzte Position). */
    data object NoFix : LocationResult

    data class Failure(val reason: String) : LocationResult
}

class LocationRepository(context: Context) {

    private val appContext = context.applicationContext
    private val fused = LocationServices.getFusedLocationProviderClient(appContext)

    /**
     * Fragt eine aktuelle Position ab.
     *
     * Darf in keinem Fall abstürzen und nie endlos laden.
     */
    @SuppressLint("MissingPermission")
    suspend fun currentLocation(): LocationResult {
        // TODO (Teil A):
        //  1. Recht prüfen (FINE oder COARSE erteilt?)                       -> sonst NoPermission
        val fine = isGranted(ACCESS_FINE_LOCATION)
        val coarse = isGranted(ACCESS_COARSE_LOCATION)
        if (!fine && !coarse) return LocationResult.NoPermission

        //  2. Standortdienste an? (LocationManagerCompat.isLocationEnabled)  -> sonst ServicesDisabled
        val locationManager = appContext.getSystemService(LocationManager::class.java)
            ?: return LocationResult.Failure("Standortdienst ist auf diesem Gerät nicht verfügbar.")
        if (!LocationManagerCompat.isLocationEnabled(locationManager)) {
            return LocationResult.ServicesDisabled
        }

        //  3. Position mit fused.getCurrentLocation(...) abfragen, mit Timeout (siehe README)
        //     Kommt nichts?                                                   -> NoFix
        val priority = if (fine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        val cancellation = CancellationTokenSource()
        val location = try {
            withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
                fused.getCurrentLocation(priority, cancellation.token).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            return LocationResult.NoPermission
        } catch (e: Exception) {
            return LocationResult.Failure("Der Standort konnte nicht abgefragt werden!")
        } finally {
            cancellation.cancel()
        }

        //  4. Nur COARSE erteilt? Dann approximate = true
        //  Kein `!!` verwenden.
        if (location == null) return LocationResult.NoFix

        return LocationResult.Success(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
            approximate = !fine,
        )
    }

    // Aus Präsenentation (Folie 20) etwas angepasst, so dass einzelnd abgefragt wird
    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED
}