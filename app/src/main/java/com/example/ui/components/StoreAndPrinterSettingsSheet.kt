package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.StoreProfile
import com.example.util.PairedPrinterDevice
import com.example.util.ThermalPrinterService
import com.example.util.formatCoordText
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreAndPrinterSettingsSheet(
    storeProfile: StoreProfile,
    userEmail: String?,
    onDismiss: () -> Unit,
    onSaveProfile: (StoreProfile) -> Unit,
    onSignOut: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var storeName by remember(storeProfile) { mutableStateOf(storeProfile.storeName) }
    var phone by remember(storeProfile) { mutableStateOf(storeProfile.phone) }
    var addressText by remember(storeProfile) { mutableStateOf(storeProfile.addressText) }
    var storeLat by remember(storeProfile) { mutableStateOf(storeProfile.storeLat) }
    var storeLng by remember(storeProfile) { mutableStateOf(storeProfile.storeLng) }
    var receiptFooter by remember(storeProfile) { mutableStateOf(storeProfile.receiptFooter) }
    var printerName by remember(storeProfile) { mutableStateOf(storeProfile.printerName) }
    var printerAddress by remember(storeProfile) { mutableStateOf(storeProfile.printerAddress) }

    var showMapPicker by remember { mutableStateOf(false) }
    var pairedDevices by remember { mutableStateOf<List<PairedPrinterDevice>>(emptyList()) }
    var btStatus by remember { mutableStateOf<String?>(null) }

    fun loadPairedPrinters() {
        ThermalPrinterService.getPairedDevices(context)
            .onSuccess { devices ->
                pairedDevices = devices
                btStatus = if (devices.isEmpty()) {
                    "Belum ada printer Bluetooth yang dipasangkan di Setelan Android."
                } else {
                    "Ditemukan ${devices.size} perangkat Bluetooth terpasang."
                }
            }
            .onFailure { err ->
                btStatus = err.localizedMessage ?: "Gagal membaca perangkat Bluetooth."
            }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            loadPairedPrinters()
        } else {
            btStatus = "Izin Bluetooth ditolak. Aktifkan izin perangkat sekitar untuk memilih printer."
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pengaturan Toko, Peta & Printer",
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup pengaturan")
                }
            }

            OutlinedTextField(
                value = storeName,
                onValueChange = { storeName = it },
                label = { Text("Nama Toko pada Nota") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("store_name_input")
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Nomor Telepon / WhatsApp Toko") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("store_phone_input")
            )

            OutlinedTextField(
                value = addressText,
                onValueChange = { addressText = it },
                label = { Text("Alamat Toko") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("store_address_input")
            )

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pin Lokasi Toko (Google Maps)", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = formatCoordText(storeLat, storeLng) ?: "Belum ada pin lokasi toko",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { showMapPicker = true },
                        modifier = Modifier.testTag("store_map_pin_button")
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Atur Pin")
                    }
                }
            }

            OutlinedTextField(
                value = receiptFooter,
                onValueChange = { receiptFooter = it },
                label = { Text("Catatan Kaki Nota") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider()

            Text(
                text = "Printer Thermal Bluetooth (58mm)",
                style = MaterialTheme.typography.titleMedium
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = printerName.ifBlank { "Belum ada printer dipilih" },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (printerAddress.isNotBlank()) {
                                    Text(
                                        text = printerAddress,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                    !ThermalPrinterService.hasBluetoothConnectPermission(context)
                                ) {
                                    btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                } else {
                                    loadPairedPrinters()
                                }
                            },
                            modifier = Modifier.testTag("scan_paired_printers_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cari")
                        }
                    }

                    if (btStatus != null) {
                        Text(
                            text = btStatus ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    pairedDevices.forEach { device ->
                        val selected = device.address == printerAddress
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    printerName = device.name
                                    printerAddress = device.address
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(device.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(device.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Terpilih",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    if (printerAddress.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    ThermalPrinterService.printTestPage(
                                        context,
                                        printerAddress,
                                        storeName
                                    ).onSuccess {
                                        onFeedback("Tes cetak berhasil dikirim ke $printerName.")
                                    }.onFailure { err ->
                                        onFeedback(err.localizedMessage ?: "Tes cetak gagal.")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tes Cetak Printer")
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onSaveProfile(
                        storeProfile.copy(
                            storeName = storeName.trim().ifBlank { "Camp Cleaner" },
                            phone = phone.trim(),
                            addressText = addressText.trim(),
                            storeLat = storeLat,
                            storeLng = storeLng,
                            receiptFooter = receiptFooter.trim(),
                            printerName = printerName.trim(),
                            printerAddress = printerAddress.trim()
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_store_settings_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Simpan Pengaturan")
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Akun Google Terhubung", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = userEmail ?: "Pengguna Terautentikasi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Keluar")
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    if (showMapPicker) {
        MapPinPickerSheet(
            title = "Pin Lokasi Toko",
            initialAddress = addressText,
            initialLat = storeLat,
            initialLng = storeLng,
            onDismiss = { showMapPicker = false },
            onConfirm = { newAddr, lat, lng ->
                if (newAddr.isNotBlank()) addressText = newAddr
                storeLat = lat
                storeLng = lng
                showMapPicker = false
            }
        )
    }
}
