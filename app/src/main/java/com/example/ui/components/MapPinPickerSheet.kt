package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.util.formatCoordText
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val DEFAULT_INDONESIA_LAT_LNG = LatLng(-6.9175, 107.6191) // Bandung default

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapPinPickerSheet(
    title: String,
    initialAddress: String,
    initialLat: Double?,
    initialLng: Double?,
    onDismiss: () -> Unit,
    onConfirm: (address: String, lat: Double?, lng: Double?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val hasValidMapsKey = remember {
        BuildConfig.MAPS_API_KEY.isNotBlank() && BuildConfig.MAPS_API_KEY != "MY_MAPS_API_KEY"
    }

    var addressText by remember { mutableStateOf(initialAddress) }
    var pinnedLatLng by remember {
        mutableStateOf(
            if (initialLat != null && initialLng != null) LatLng(initialLat, initialLng)
            else DEFAULT_INDONESIA_LAT_LNG
        )
    }
    var hasUserPinned by remember { mutableStateOf(initialLat != null && initialLng != null) }
    var locationStatus by remember { mutableStateOf<String?>(null) }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(pinnedLatLng, if (hasUserPinned) 15f else 12f)
    }

    fun resolveAddress(latLng: LatLng) {
        scope.launch {
            val resolved = reverseGeocodeAddress(context, latLng)
            if (!resolved.isNullOrBlank()) {
                addressText = resolved
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun centerOnCurrentLocation() {
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                val target = LatLng(loc.latitude, loc.longitude)
                pinnedLatLng = target
                hasUserPinned = true
                locationStatus = null
                scope.launch {
                    cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(target, 16f))
                }
                resolveAddress(target)
            } else {
                locationStatus = "Lokasi perangkat belum tersedia. Ketuk peta untuk menaruh pin."
            }
        }.addOnFailureListener {
            locationStatus = "Tidak dapat mengambil lokasi saat ini."
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            centerOnCurrentLocation()
        } else {
            locationStatus = "Izin lokasi ditolak. Ketuk peta atau isi alamat secara manual."
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup peta")
                }
            }

            if (!hasValidMapsKey) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Kunci Google Maps (MAPS_API_KEY) belum diatur di panel Secrets AI Studio. Anda tetap dapat menyimpan koordinat & alamat secara manual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState,
                    uiSettings = MapUiSettings(
                        zoomControlsEnabled = true,
                        myLocationButtonEnabled = false
                    ),
                    onMapClick = { latLng ->
                        pinnedLatLng = latLng
                        hasUserPinned = true
                        resolveAddress(latLng)
                    }
                ) {
                    Marker(
                        state = MarkerState(position = pinnedLatLng),
                        title = title,
                        snippet = formatCoordText(pinnedLatLng.latitude, pinnedLatLng.longitude)
                    )
                }

                FilledTonalButton(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            centerOnCurrentLocation()
                        } else {
                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .testTag("map_my_location_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Gunakan lokasi saat ini",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Lokasi Saya")
                }
            }

            if (locationStatus != null) {
                Text(
                    text = locationStatus ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (hasUserPinned) {
                        "Koordinat Pin: ${formatCoordText(pinnedLatLng.latitude, pinnedLatLng.longitude)} (Ketuk peta untuk memindahkan pin)"
                    } else {
                        "Ketuk area peta di atas untuk menaruh pin koordinat."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            OutlinedTextField(
                value = addressText,
                onValueChange = { addressText = it },
                label = { Text("Detail Alamat / Patokan") },
                placeholder = { Text("Contoh: Jl. Soekarno Hatta No. 12, depan ruko biru") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("map_address_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initialLat != null && initialLng != null) {
                    OutlinedButton(
                        onClick = {
                            onConfirm(addressText.trim(), null, null)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hapus Pin")
                    }
                }
                Button(
                    onClick = {
                        val finalLat = if (hasUserPinned) pinnedLatLng.latitude else null
                        val finalLng = if (hasUserPinned) pinnedLatLng.longitude else null
                        onConfirm(addressText.trim(), finalLat, finalLng)
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("map_confirm_pin_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan Lokasi")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Suppress("DEPRECATION")
private suspend fun reverseGeocodeAddress(context: Context, latLng: LatLng): String? =
    withContext(Dispatchers.IO) {
        try {
            if (!Geocoder.isPresent()) return@withContext null
            val geocoder = Geocoder(context, Locale("id", "ID"))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                var resultAddr: String? = null
                val latch = java.util.concurrent.CountDownLatch(1)
                geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1) { list ->
                    resultAddr = list.firstOrNull()?.getAddressLine(0)
                    latch.countDown()
                }
                latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
                resultAddr
            } else {
                geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1)
                    ?.firstOrNull()
                    ?.getAddressLine(0)
            }
        } catch (_: Exception) {
            null
        }
    }
