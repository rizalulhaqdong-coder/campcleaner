package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.SaleTransaction
import com.example.data.model.StoreProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfReceiptGenerator {

    suspend fun generateReceiptPdf(
        context: Context,
        store: StoreProfile,
        tx: SaleTransaction
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
            val safeName = tx.receiptNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val outFile = File(receiptsDir, "Nota_${safeName}.pdf")

            val pageWidth = 420
            val estimatedHeight = 620 + (tx.items.size * 34) +
                (if (tx.deliveryAddress.isNotBlank()) 50 else 0) +
                (if (tx.deliveryLat != null) 30 else 0) +
                (if (store.storeLat != null) 30 else 0)

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, estimatedHeight, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            drawReceiptOnCanvas(context, canvas, pageWidth, store, tx)

            doc.finishPage(page)
            FileOutputStream(outFile).use { fos ->
                doc.writeTo(fos)
            }
            doc.close()
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun drawReceiptOnCanvas(
        context: Context,
        canvas: Canvas,
        width: Int,
        store: StoreProfile,
        tx: SaleTransaction
    ) {
        canvas.drawColor(Color.WHITE)
        val margin = 24f
        var y = 26f

        val logoBmp = BitmapFactory.decodeResource(context.resources, R.drawable.logo_camp_cleaner_full)
        if (logoBmp != null) {
            val logoSize = 72
            val left = (width - logoSize) / 2
            val destRect = Rect(left, y.toInt(), left + logoSize, y.toInt() + logoSize)
            canvas.drawBitmap(logoBmp, null, destRect, Paint(Paint.ANTI_ALIAS_FLAG))
            logoBmp.recycle()
            y += logoSize + 12f
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2A3D")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#526D82")
            textSize = 11f
            textAlign = Paint.Align.CENTER
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2A3D")
            textSize = 11.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2A3D")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2A3D")
            textSize = 11.5f
            textAlign = Paint.Align.RIGHT
        }
        val rightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0089CF")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#D8E6EE")
            strokeWidth = 1.2f
        }

        val centerX = width / 2f
        canvas.drawText(store.storeName.ifBlank { "Camp Cleaner" }, centerX, y, titlePaint)
        y += 18f

        if (store.addressText.isNotBlank()) {
            y = drawWrappedCentered(canvas, store.addressText, centerX, y, width - 48f, subCenterPaint)
        }
        if (store.phone.isNotBlank()) {
            canvas.drawText("Telp/WA: ${store.phone}", centerX, y, subCenterPaint)
            y += 15f
        }
        formatMapsUrl(store.storeLat, store.storeLng)?.let { url ->
            canvas.drawText("Pin Lokasi Toko: $url", centerX, y, subCenterPaint)
            y += 16f
        }

        y += 6f
        canvas.drawLine(margin, y, width - margin, y, linePaint)
        y += 18f

        canvas.drawText("No. Nota: ${tx.receiptNumber}", margin, y, boldPaint)
        canvas.drawText(tx.parsedPaymentMethod.label, width - margin, y, rightPaint)
        y += 16f
        canvas.drawText("Tanggal: ${formatTimestampId(tx.createdAt)}", margin, y, labelPaint)
        y += 16f

        if (tx.customerName.isNotBlank()) {
            canvas.drawText("Pelanggan: ${tx.customerName}", margin, y, labelPaint)
            y += 15f
        }
        if (tx.customerPhone.isNotBlank()) {
            canvas.drawText("Telepon: ${tx.customerPhone}", margin, y, labelPaint)
            y += 15f
        }
        if (tx.deliveryAddress.isNotBlank()) {
            y = drawWrappedLeft(canvas, "Alamat Kirim: ${tx.deliveryAddress}", margin, y, width - margin * 2, labelPaint)
        }
        formatMapsUrl(tx.deliveryLat, tx.deliveryLng)?.let { dUrl ->
            canvas.drawText("Pin Maps Kirim: $dUrl", margin, y, subCenterPaint.apply { textAlign = Paint.Align.LEFT })
            subCenterPaint.textAlign = Paint.Align.CENTER
            y += 16f
        }

        y += 4f
        canvas.drawLine(margin, y, width - margin, y, linePaint)
        y += 18f

        tx.items.forEach { item ->
            canvas.drawText(item.productName, margin, y, boldPaint)
            y += 15f
            canvas.drawText("${item.qty} ${item.unit} x ${formatRupiah(item.unitPrice)}", margin, y, labelPaint)
            canvas.drawText(formatRupiah(item.lineTotal), width - margin, y, rightPaint)
            y += 19f
        }

        canvas.drawLine(margin, y, width - margin, y, linePaint)
        y += 18f

        canvas.drawText("Subtotal", margin, y, labelPaint)
        canvas.drawText(formatRupiah(tx.subtotal), width - margin, y, rightPaint)
        y += 16f

        if (tx.discount > 0L) {
            canvas.drawText("Diskon", margin, y, labelPaint)
            canvas.drawText("-${formatRupiah(tx.discount)}", width - margin, y, rightPaint)
            y += 16f
        }

        canvas.drawText("TOTAL TAGIHAN", margin, y, boldPaint.apply { textSize = 13.5f })
        canvas.drawText(formatRupiah(tx.totalAmount), width - margin, y, rightBoldPaint)
        y += 18f

        canvas.drawText("Dibayar (${tx.parsedPaymentMethod.label})", margin, y, labelPaint)
        canvas.drawText(formatRupiah(tx.paidAmount), width - margin, y, rightPaint)
        y += 16f

        canvas.drawText("Kembalian", margin, y, labelPaint)
        canvas.drawText(formatRupiah(tx.changeAmount), width - margin, y, rightPaint)
        y += 20f

        canvas.drawLine(margin, y, width - margin, y, linePaint)
        y += 22f

        if (store.receiptFooter.isNotBlank()) {
            drawWrappedCentered(canvas, store.receiptFooter, centerX, y, width - 48f, subCenterPaint)
        }
    }

    private fun drawWrappedCentered(
        canvas: Canvas,
        text: String,
        centerX: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint
    ): Float {
        var y = startY
        val words = text.split(" ")
        var line = StringBuilder()
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line.toString(), centerX, y, paint)
                y += 15f
                line = StringBuilder(word)
            } else {
                line = StringBuilder(candidate)
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line.toString(), centerX, y, paint)
            y += 15f
        }
        return y
    }

    private fun drawWrappedLeft(
        canvas: Canvas,
        text: String,
        startX: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint
    ): Float {
        var y = startY
        val words = text.split(" ")
        var line = StringBuilder()
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line.toString(), startX, y, paint)
                y += 15f
                line = StringBuilder(word)
            } else {
                line = StringBuilder(candidate)
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line.toString(), startX, y, paint)
            y += 15f
        }
        return y
    }

    fun sharePdfFile(context: Context, pdfFile: File, receiptNumber: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Nota Camp Cleaner - $receiptNumber")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Nota PDF"))
    }

    fun printPdfWithAndroidPrintManager(context: Context, pdfFile: File, receiptNumber: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("Nota_$receiptNumber.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage)
                }
            }
        }
        printManager.print("Nota Camp Cleaner $receiptNumber", adapter, PrintAttributes.Builder().build())
    }

    fun sharePlainTextReceipt(context: Context, store: StoreProfile, tx: SaleTransaction) {
        val sb = StringBuilder()
        sb.append("*${store.storeName.ifBlank { "Camp Cleaner" }}*\n")
        if (store.addressText.isNotBlank()) sb.append("${store.addressText}\n")
        if (store.phone.isNotBlank()) sb.append("Telp/WA: ${store.phone}\n")
        formatMapsUrl(store.storeLat, store.storeLng)?.let { sb.append("Lokasi Toko: $it\n") }
        sb.append("--------------------------\n")
        sb.append("No. Nota: ${tx.receiptNumber}\n")
        sb.append("Tanggal: ${formatTimestampId(tx.createdAt)}\n")
        if (tx.customerName.isNotBlank()) sb.append("Pelanggan: ${tx.customerName}\n")
        if (tx.deliveryAddress.isNotBlank()) sb.append("Alamat Kirim: ${tx.deliveryAddress}\n")
        formatMapsUrl(tx.deliveryLat, tx.deliveryLng)?.let { sb.append("Pin Pengiriman: $it\n") }
        sb.append("--------------------------\n")
        tx.items.forEach { item ->
            sb.append("${item.productName}\n")
            sb.append("  ${item.qty} ${item.unit} x ${formatRupiah(item.unitPrice)} = ${formatRupiah(item.lineTotal)}\n")
        }
        sb.append("--------------------------\n")
        sb.append("Subtotal: ${formatRupiah(tx.subtotal)}\n")
        if (tx.discount > 0L) sb.append("Diskon: -${formatRupiah(tx.discount)}\n")
        sb.append("*TOTAL: ${formatRupiah(tx.totalAmount)}*\n")
        sb.append("Bayar (${tx.parsedPaymentMethod.label}): ${formatRupiah(tx.paidAmount)}\n")
        sb.append("Kembalian: ${formatRupiah(tx.changeAmount)}\n")
        if (store.receiptFooter.isNotBlank()) sb.append("\n${store.receiptFooter}")

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Nota Teks"))
    }
}
