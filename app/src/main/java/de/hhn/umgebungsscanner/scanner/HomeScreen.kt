package de.hhn.umgebungsscanner.scanner

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.CAMERA
import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.hhn.umgebungsscanner.data.LocationRepository
import de.hhn.umgebungsscanner.data.LocationResult
import de.hhn.umgebungsscanner.data.PermissionLogger
import de.hhn.umgebungsscanner.data.PermissionLogger.PermissionEvent
import de.hhn.umgebungsscanner.ui.components.FeatureCard
import de.hhn.umgebungsscanner.ui.components.IconBubble
import de.hhn.umgebungsscanner.ui.components.NoticeCard
import de.hhn.umgebungsscanner.ui.components.SoftCard
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

private val LOCATION_PERMISSIONS = arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)
private val CAMERA_PERMISSIONS = arrayOf(CAMERA)
/**
 * Teil A: Umgebungsscanner.
 *
 * Standort anzeigen, Foto aufnehmen, Permissions zur Laufzeit anfragen und alle Fehlerfälle
 * mit einer verständlichen Meldung behandeln.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    matrikel: String,
    onOpenChallenge: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locationRepository = remember { LocationRepository(context) }
    val activity = LocalActivity.current
    val permissionLogger = remember { PermissionLogger(context) }
    var scanRunning by remember { mutableStateOf(false) }

    // Zustand des Scanners. Achtung: remember überlebt das Drehen des Geräts nicht (siehe Bonus).
    var location by remember { mutableStateOf<LocationResult?>(null) }
    var loadingLocation by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var locationNotice by remember { mutableStateOf<Notice?>(null) }
    var cameraNotice by remember { mutableStateOf<Notice?>(null) }

    fun fetchLocation() {
        if (loadingLocation) return
        loadingLocation = true
        locationNotice = null
        scope.launch {
            val result = locationRepository.currentLocation()
            location = result
            loadingLocation = false
            // TODO (Teil A): Je nach Ergebnis eine passende Meldung setzen (locationNotice = Notice(...)),
            //  z. B. bei ServicesDisabled mit Button "Standort einschalten".
            locationNotice = when (result) {
                is LocationResult.Success -> null
                LocationResult.NoPermission -> Notice(
                    title = "Kein Standortrecht",
                    message = "Die App darf Deinen Standort nicht abfragen.",
                    action = NoticeAction.REQUEST_LOCATION_PERMISSION,
                    actionLabel = "Erneut fragen",
                )
                LocationResult.ServicesDisabled -> Notice(
                    title = "Standort ist ausgeschaltet",
                    message = "Schalte die Standortdienste ein, damit die App deine Position bestimmen kann.",
                    action = NoticeAction.OPEN_LOCATION_SETTINGS,
                    actionLabel = "Standort einschalten",
                )
                LocationResult.NoFix -> Notice(
                    title = "Kein Standort gefunden",
                    message = "Es konnte keine Position ermittelt werden. Versuche es später erneut.",
                    action = NoticeAction.RETRY_LOCATION,
                    actionLabel = "Erneut versuchen",
                )
                is LocationResult.Failure -> Notice(
                    title = "Fehler beim Standort",
                    message = result.reason,
                    action = NoticeAction.RETRY_LOCATION,
                    actionLabel = "Erneut versuchen",
                )
            }
        }
    }

    // TODO (Teil A): Launcher für die Standort-Permission (FINE und COARSE gemeinsam) anlegen.
    //  Im Callback: erteilt -> fetchLocation(), verweigert bzw. dauerhaft verweigert -> passende Meldung.
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->

        result.forEach { (permission, wasGranted) ->
            val event = when {
                wasGranted -> PermissionEvent.ERTEILT
                activity.isPermanentlyDenied(permission) -> PermissionEvent.DAUERHAFT_VERWEIGERT
                else -> PermissionEvent.VERWEIGERT
            }
            permissionLogger.log(permission, event)
        }

        val granted = result.values.any { it }
        when {
            granted -> fetchLocation()
            activity.isPermanentlyDenied(*LOCATION_PERMISSIONS) -> {
                scanRunning = false
                locationNotice = Notice(
                    title = "Standortzugriff dauerhaft verweigert",
                    message = "Du kannst den Zugriff in den App-Einstellungen unter „Berechtigungen“ erlauben.",
                    action = NoticeAction.OPEN_APP_SETTINGS,
                    actionLabel = "Einstellungen öffnen",
                )
            }
            else -> {
                scanRunning = false
                locationNotice = Notice(
                    title = "Standortzugriff verweigert",
                    message = "Die App braucht deinen Standort, um Breiten- und Längengrad anzuzeigen.",
                    action = NoticeAction.REQUEST_LOCATION_PERMISSION,
                    actionLabel = "Erneut fragen",
                )
            }
        }
    }



    // TODO (Teil A): Launcher für die Kamera-Permission und für die Kamera (TakePicturePreview) anlegen.
    //  Abbruch der Kamera liefert null: Meldung zeigen, ein vorhandenes Foto bleibt erhalten.
    fun requestLocationPermission() {
        locationNotice = null
        permissionLogger.log(LOCATION_PERMISSIONS, PermissionEvent.ANGEFRAGT)
        locationPermissionLauncher.launch(LOCATION_PERMISSIONS)
    }


    fun startLocationFlow() {
        // TODO (Teil A): Recht schon da? -> fetchLocation(), sonst Permission anfragen
        val granted = LOCATION_PERMISSIONS.any { context.isGranted(it) }
        if (granted) fetchLocation() else requestLocationPermission()
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            photo = bitmap
            cameraNotice = null
        } else {
            cameraNotice = Notice(
                title = "Aufnahme abgebrochen",
                message = "Es wurde kein Foto aufgenommen. Ein vorhandenes Foto bleibt erhalten.",
                action = NoticeAction.RETRY_CAMERA,
                actionLabel = "Erneut aufnehmen",
                isError = false,
            )
        }
    }

    fun launchCamera() {
        if (!context.hasCameraHardware()) {
            cameraNotice = Notice("Keine Kamera", "Dieses Gerät hat keine Kamera.")
            return
        }
        try {
            cameraLauncher.launch(null)
        } catch (e: ActivityNotFoundException) {
            cameraNotice = Notice("Keine Kamera-App", "Es wurde keine App zum Aufnehmen von Fotos gefunden.")
        } catch (e: SecurityException) {
            cameraNotice = Notice(
                "Kein Kamerazugriff", "Die App darf die Kamera nicht verwenden.",
                NoticeAction.REQUEST_CAMERA_PERMISSION, "Erneut fragen",
            )
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val permanentlyDenied = activity.isPermanentlyDenied(CAMERA)

        val event = when {
            granted -> PermissionEvent.ERTEILT
            permanentlyDenied -> PermissionEvent.DAUERHAFT_VERWEIGERT
            else -> PermissionEvent.VERWEIGERT
        }
        permissionLogger.log(CAMERA, event)

        when {
            granted -> launchCamera()
            permanentlyDenied -> {
                cameraNotice = Notice(
                    title = "Kamerazugriff dauerhaft verweigert",
                    message = "Zugriff in den App-Einstellungen unter „Berechtigungen“ erlauben.",
                    action = NoticeAction.OPEN_APP_SETTINGS,
                    actionLabel = "Einstellungen öffnen",
                )
            }
            else -> {
                cameraNotice = Notice(
                    title = "Kamerazugriff verweigert",
                    message = "Ohne Kamerazugriff kann die App kein Foto aufnehmen.",
                    action = NoticeAction.REQUEST_CAMERA_PERMISSION,
                    actionLabel = "Erneut fragen",
                )
            }
        }
    }

    fun requestCameraPermission() {
        cameraNotice = null
        permissionLogger.log(CAMERA, PermissionEvent.ANGEFRAGT)
        cameraPermissionLauncher.launch(CAMERA)
    }

    fun startCameraFlow() {
        // TODO (Teil A): Recht schon da? -> Kamera starten, sonst Permission anfragen
        if (context.isGranted(CAMERA)) launchCamera() else requestCameraPermission()
    }

    fun handleAction(action: NoticeAction?, permissions: Array<String>) {
        // TODO (Teil A): Button in einer Meldung auswerten (erneut fragen, Einstellungen öffnen, ...)
        when (action) {
            NoticeAction.REQUEST_LOCATION_PERMISSION -> requestLocationPermission()
            NoticeAction.RETRY_LOCATION -> fetchLocation()
            NoticeAction.OPEN_LOCATION_SETTINGS -> context.openLocationSettings()
            NoticeAction.REQUEST_CAMERA_PERMISSION -> requestCameraPermission()
            NoticeAction.RETRY_CAMERA -> startCameraFlow()
            NoticeAction.OPEN_APP_SETTINGS -> {
                permissionLogger.log(permissions, PermissionEvent.EINSTELLUNGEN_GEOEFFNET)
                context.openAppSettings()
            }
            null -> Unit
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconBubble(
                        icon = Icons.Outlined.ViewInAr,
                        size = 46,
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                    )
                },
                title = {
                    Column {
                        Text("Umgebungsscanner", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Matr.-Nr. $matrikel",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Einstellungen", tint = MaterialTheme.colorScheme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    // TODO (Teil A): "Scan starten": erst Standort, danach Foto
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                text = { Text("Scan starten") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Erfasse Informationen über deine aktuelle Umgebung.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp, end = 24.dp),
            )

            FeatureCard(
                icon = Icons.Outlined.LocationOn,
                title = "Standort",
                subtitle = "Aktuellen Standort abrufen",
                loading = loadingLocation,
                onClick = { startLocationFlow() },
            )
            locationNotice?.let { notice ->
                NoticeCard(notice, onAction = { handleAction(notice.action, LOCATION_PERMISSIONS) }, onDismiss = { locationNotice = null })
            }

            FeatureCard(
                icon = Icons.Outlined.PhotoCamera,
                title = "Kamera",
                subtitle = "Foto aufnehmen",
                onClick = { startCameraFlow() },
            )
            cameraNotice?.let { notice ->
                NoticeCard(notice, onAction = { handleAction(notice.action, CAMERA_PERMISSIONS) }, onDismiss = { cameraNotice = null })
            }

            FeatureCard(
                icon = Icons.Outlined.SportsEsports,
                title = "Sensor Challenge",
                subtitle = "Balance Challenge mit dem Gyroskop",
                highlighted = true,
                onClick = onOpenChallenge,
            )

            CurrentDataCard(
                location = location,
                loadingLocation = loadingLocation,
                photo = photo,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun CurrentDataCard(
    location: LocationResult?,
    loadingLocation: Boolean,
    photo: Bitmap?,
    modifier: Modifier = Modifier,
) {
    SoftCard(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(16.dp))
                Text("Aktuelle Daten", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.size(14.dp))

            DataRow(Icons.Outlined.LocationOn, "Standort") {
                when {
                    loadingLocation -> DataValue("Wird ermittelt …")
                    location == null -> DataValue("Noch nicht erfasst")
                    location is LocationResult.Success -> Column {
                        DataValue(formatCoordinates(location.latitude, location.longitude), strong = true)
                        val accuracy = location.accuracyMeters?.let { "Genauigkeit ±${it.toInt()} m" } ?: "Genauigkeit unbekannt"
                        DataValue(if (location.approximate) "$accuracy · ungefähr" else accuracy)
                    }
                    location is LocationResult.Failure -> DataValue(location.reason, isError = true)
                    else -> DataValue("Kein Standort", isError = true)
                }
            }
            DataRow(Icons.Outlined.PhotoCamera, "Foto") {
                DataValue(if (photo != null) "Aufgenommen" else "Kein Foto", strong = photo != null)
            }

            photo?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = "Aufgenommenes Foto",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
            }
        }
    }
}

@Composable
private fun DataRow(icon: ImageVector, label: String, value: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(110.dp),
        )
        Column(Modifier.weight(1f)) { value() }
    }
}

@Composable
private fun DataValue(text: String, isError: Boolean = false, strong: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (strong) FontWeight.Medium else FontWeight.Normal,
        color = when {
            isError -> MaterialTheme.colorScheme.error
            strong -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.padding(top = 2.dp),
    )
}

private fun formatCoordinates(latitude: Double, longitude: Double): String {
    val lat = String.format(Locale.GERMANY, "%.5f° %s", abs(latitude), if (latitude >= 0) "N" else "S")
    val lon = String.format(Locale.GERMANY, "%.5f° %s", abs(longitude), if (longitude >= 0) "O" else "W")
    return "$lat, $lon"
}
