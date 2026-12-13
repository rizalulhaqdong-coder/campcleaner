package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MovementType(val label: String) {
    IN("Stok Masuk"),
    OUT("Stok Keluar"),
    ADJUST("Penyesuaian"),
    SALE("Penjualan")
}

enum class PaymentMethod(val label: String) {
    TUNAI("Tunai"),
    QRIS("QRIS"),
    TRANSFER("Transfer")
}

enum class TransactionStatus(val label: String) {
    COMPLETED("Selesai"),
    VOID("Dibatalkan")
}

@Keep
@IgnoreExtraProperties
data class StoreProfile(
    @DocumentId val id: String = "store",
    val userId: String = "",
    val storeName: String = "Camp Cleaner",
    val phone: String = "",
    val addressText: String = "",
    val storeLat: Double? = null,
    val storeLng: Double? = null,
    val receiptFooter: String = "Terima kasih telah berbelanja di Camp Cleaner!",
    val printerName: String = "",
    val printerAddress: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sku: String = "",
    val category: String = "Pembersih",
    val unit: String = "pcs",
    val costPrice: Long = 0L,
    val sellingPrice: Long = 0L,
    val stockQty: Long = 0L,
    val minStockAlert: Long = 5L,
    val photoBase64: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val profitPerUnit: Long
        get() = sellingPrice - costPrice

    val marginPercent: Double
        get() = if (sellingPrice > 0L) ((sellingPrice - costPrice).toDouble() / sellingPrice.toDouble()) * 100.0 else 0.0

    val stockStatus: StockStatus
        get() = when {
            stockQty <= 0L -> StockStatus.OUT_OF_STOCK
            stockQty <= minStockAlert -> StockStatus.LOW_STOCK
            else -> StockStatus.AVAILABLE
        }
}

enum class StockStatus(val label: String) {
    AVAILABLE("Tersedia"),
    LOW_STOCK("Menipis"),
    OUT_OF_STOCK("Habis")
}

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val movementType: String = MovementType.IN.name,
    val quantityDelta: Long = 0L,
    val stockBefore: Long = 0L,
    val stockAfter: Long = 0L,
    val note: String = "",
    val createdAt: Timestamp? = null
) {
    val parsedType: MovementType
        get() = enumValues<MovementType>().firstOrNull { it.name == movementType } ?: MovementType.ADJUST
}

@Keep
@IgnoreExtraProperties
data class TransactionLineItem(
    val productId: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val unitPrice: Long = 0L,
    val qty: Long = 1L,
    val lineTotal: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class SaleTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val receiptNumber: String = "",
    val items: List<TransactionLineItem> = emptyList(),
    val subtotal: Long = 0L,
    val discount: Long = 0L,
    val totalAmount: Long = 0L,
    val paidAmount: Long = 0L,
    val changeAmount: Long = 0L,
    val paymentMethod: String = PaymentMethod.TUNAI.name,
    val customerName: String = "",
    val customerPhone: String = "",
    val deliveryAddress: String = "",
    val deliveryLat: Double? = null,
    val deliveryLng: Double? = null,
    val status: String = TransactionStatus.COMPLETED.name,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedPaymentMethod: PaymentMethod
        get() = enumValues<PaymentMethod>().firstOrNull { it.name == paymentMethod } ?: PaymentMethod.TUNAI

    val parsedStatus: TransactionStatus
        get() = enumValues<TransactionStatus>().firstOrNull { it.name == status } ?: TransactionStatus.COMPLETED
}

data class CartItem(
    val product: Product,
    val quantity: Long
) {
    val lineTotal: Long
        get() = product.sellingPrice * quantity
}
