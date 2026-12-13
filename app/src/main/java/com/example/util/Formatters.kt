package com.example.util

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val indonesiaLocale = Locale.forLanguageTag("id-ID")

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(indonesiaLocale)
    val prefix = if (amount < 0) "-Rp " else "Rp "
    return prefix + formatter.format(kotlin.math.abs(amount))
}

fun formatTimestampId(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", indonesiaLocale)
    return sdf.format(date)
}

fun generateReceiptNumber(): String {
    val sdf = SimpleDateFormat("yyMMdd-HHmmss", Locale.US)
    return "CC-${sdf.format(Date())}"
}

fun formatMapsUrl(lat: Double?, lng: Double?): String? {
    if (lat == null || lng == null) return null
    return String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lng)
}

fun formatCoordText(lat: Double?, lng: Double?): String? {
    if (lat == null || lng == null) return null
    return String.format(Locale.US, "%.5f, %.5f", lat, lng)
}
