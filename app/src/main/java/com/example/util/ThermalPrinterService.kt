package com.example.util

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.SaleTransaction
import com.example.data.model.StoreProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.UUID

data class PairedPrinterDevice(
    val name: String,
    val address: String
)

object ThermalPrinterService {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private const val LINE_WIDTH = 32

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(context: Context): Result<List<PairedPrinterDevice>> {
        if (!hasBluetoothConnectPermission(context)) {
            return Result.failure(SecurityException("Izin Bluetooth belum diberikan."))
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = manager?.adapter
        if (adapter == null) {
            return Result.failure(IllegalStateException("Perangkat tidak mendukung Bluetooth."))
        }
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Aktifkan Bluetooth terlebih dahulu di pengaturan perangkat."))
        }
        val paired = adapter.bondedDevices.orEmpty()
            .map { device ->
                PairedPrinterDevice(
                    name = device.name?.takeIf { it.isNotBlank() } ?: "Printer Bluetooth",
                    address = device.address
                )
            }
            .sortedBy { it.name }
        return Result.success(paired)
    }

    suspend fun printReceipt(
        context: Context,
        printerAddress: String,
        store: StoreProfile,
        transaction: SaleTransaction
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val bytes = buildEscPosReceipt(store, transaction)
        sendBytesToPrinter(context, printerAddress, bytes)
    }

    suspend fun printTestPage(
        context: Context,
        printerAddress: String,
        storeName: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val out = ByteArrayOutputStream()
        val charset = Charset.forName("UTF-8")
        out.write(byteArrayOf(0x1B, 0x40)) // ESC @ Init
        out.write(byteArrayOf(0x1B, 0x61, 0x01)) // Center
        out.write(byteArrayOf(0x1B, 0x45, 0x01)) // Bold ON
        out.write("${storeName.ifBlank { "CAMP CLEANER" }}\n".toByteArray(charset))
        out.write(byteArrayOf(0x1B, 0x45, 0x00)) // Bold OFF
        out.write("TES CETAK PRINTER THERMAL\n".toByteArray(charset))
        out.write("--------------------------------\n".toByteArray(charset))
        out.write("Koneksi ESC/POS 58mm berhasil!\n".toByteArray(charset))
        out.write("Siap mencetak nota penjualan.\n".toByteArray(charset))
        out.write("--------------------------------\n\n\n".toByteArray(charset))
        sendBytesToPrinter(context, printerAddress, out.toByteArray())
    }

    @SuppressLint("MissingPermission")
    private fun sendBytesToPrinter(
        context: Context,
        printerAddress: String,
        payload: ByteArray
    ): Result<Unit> {
        if (!hasBluetoothConnectPermission(context)) {
            return Result.failure(SecurityException("Izin Bluetooth belum diberikan."))
        }
        if (printerAddress.isBlank()) {
            return Result.failure(IllegalArgumentException("Pilih printer thermal di Pengaturan Toko terlebih dahulu."))
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter
            ?: return Result.failure(IllegalStateException("Bluetooth tidak tersedia di perangkat ini."))
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Bluetooth sedang nonaktif. Nyalakan Bluetooth terlebih dahulu."))
        }

        return try {
            val device: BluetoothDevice = adapter.getRemoteDevice(printerAddress)
            adapter.cancelDiscovery()
            device.createRfcommSocketToServiceRecord(SPP_UUID).use { socket ->
                socket.connect()
                socket.outputStream.use { os ->
                    os.write(payload)
                    os.flush()
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Gagal mencetak ke printer ($printerAddress): ${e.localizedMessage ?: "Pastikan printer menyala dan dalam jangkauan."}"
                )
            )
        }
    }

    private fun buildEscPosReceipt(store: StoreProfile, tx: SaleTransaction): ByteArray {
        val out = ByteArrayOutputStream()
        val charset = Charset.forName("UTF-8")

        fun writeText(text: String) {
            out.write(text.toByteArray(charset))
        }

        fun leftRight(left: String, right: String): String {
            val trimmedLeft = left.take(LINE_WIDTH - right.length - 1).ifEmpty { left.take(16) }
            val spaces = (LINE_WIDTH - trimmedLeft.length - right.length).coerceAtLeast(1)
            return trimmedLeft + " ".repeat(spaces) + right + "\n"
        }

        out.write(byteArrayOf(0x1B, 0x40)) // Init
        out.write(byteArrayOf(0x1B, 0x61, 0x01)) // Center
        out.write(byteArrayOf(0x1B, 0x45, 0x01)) // Bold ON
        writeText("${store.storeName.ifBlank { "CAMP CLEANER" }.uppercase()}\n")
        out.write(byteArrayOf(0x1B, 0x45, 0x00)) // Bold OFF

        if (store.addressText.isNotBlank()) {
            writeText("${store.addressText}\n")
        }
        if (store.phone.isNotBlank()) {
            writeText("Telp/WA: ${store.phone}\n")
        }
        formatCoordText(store.storeLat, store.storeLng)?.let { coord ->
            writeText("Pin Toko: $coord\n")
        }

        out.write(byteArrayOf(0x1B, 0x61, 0x00)) // Left
        writeText("--------------------------------\n")
        writeText("No. Nota : ${tx.receiptNumber}\n")
        writeText("Tanggal  : ${formatTimestampId(tx.createdAt)}\n")
        writeText("Bayar    : ${tx.parsedPaymentMethod.label}\n")
        if (tx.customerName.isNotBlank()) {
            writeText("Pelanggan: ${tx.customerName}\n")
        }
        if (tx.customerPhone.isNotBlank()) {
            writeText("HP       : ${tx.customerPhone}\n")
        }
        if (tx.deliveryAddress.isNotBlank()) {
            writeText("Kirim ke : ${tx.deliveryAddress}\n")
        }
        formatCoordText(tx.deliveryLat, tx.deliveryLng)?.let { dCoord ->
            writeText("Pin Kirim: $dCoord\n")
        }
        writeText("--------------------------------\n")

        tx.items.forEach { item ->
            writeText("${item.productName}\n")
            val qtyPrice = "${item.qty} ${item.unit} x ${formatRupiah(item.unitPrice)}"
            val totalStr = formatRupiah(item.lineTotal)
            writeText(leftRight(qtyPrice, totalStr))
        }

        writeText("--------------------------------\n")
        writeText(leftRight("Subtotal", formatRupiah(tx.subtotal)))
        if (tx.discount > 0L) {
            writeText(leftRight("Diskon", "-${formatRupiah(tx.discount)}"))
        }
        out.write(byteArrayOf(0x1B, 0x45, 0x01)) // Bold ON
        writeText(leftRight("TOTAL", formatRupiah(tx.totalAmount)))
        out.write(byteArrayOf(0x1B, 0x45, 0x00)) // Bold OFF
        writeText(leftRight("Dibayar", formatRupiah(tx.paidAmount)))
        writeText(leftRight("Kembalian", formatRupiah(tx.changeAmount)))
        writeText("--------------------------------\n")

        out.write(byteArrayOf(0x1B, 0x61, 0x01)) // Center
        if (store.receiptFooter.isNotBlank()) {
            writeText("${store.receiptFooter}\n")
        }
        formatMapsUrl(store.storeLat, store.storeLng)?.let { url ->
            writeText("Lokasi Toko:\n$url\n")
        }
        writeText("\n\n\n")
        out.write(byteArrayOf(0x1D, 0x56, 0x00)) // Full cut if supported
        return out.toByteArray()
    }
}
