package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CartItem
import com.example.data.model.MovementType
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.SaleTransaction
import com.example.data.model.StockMovement
import com.example.data.model.StoreProfile
import com.example.data.model.UiState
import com.example.data.repository.CampCleanerRepository
import com.example.util.generateReceiptNumber
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CartCheckoutState(
    val items: Map<String, Long> = emptyMap(), // productId -> qty
    val discountText: String = "",
    val paidAmountText: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.TUNAI,
    val customerName: String = "",
    val customerPhone: String = "",
    val deliveryAddress: String = "",
    val deliveryLat: Double? = null,
    val deliveryLng: Double? = null,
    val isSubmitting: Boolean = false
)

class CampCleanerViewModel(
    private val repository: CampCleanerRepository,
    private val currentUserId: String
) : ViewModel() {

    val storeProfileState: StateFlow<UiState<StoreProfile>> = repository.observeStoreProfile(currentUserId)
        .map<StoreProfile, UiState<StoreProfile>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Gagal memuat profil toko", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat profil toko"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeProducts(currentUserId)
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Gagal memuat data produk", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat data produk"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val stockMovementsState: StateFlow<UiState<List<StockMovement>>> = repository.observeStockMovements(currentUserId)
        .map<List<StockMovement>, UiState<List<StockMovement>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Gagal memuat riwayat mutasi stok", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat riwayat mutasi stok"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val transactionsState: StateFlow<UiState<List<SaleTransaction>>> = repository.observeTransactions(currentUserId)
        .map<List<SaleTransaction>, UiState<List<SaleTransaction>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Gagal memuat riwayat transaksi", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat riwayat transaksi"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _cartState = MutableStateFlow(CartCheckoutState())
    val cartState: StateFlow<CartCheckoutState> = _cartState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _activeReceipt = MutableStateFlow<SaleTransaction?>(null)
    val activeReceipt: StateFlow<SaleTransaction?> = _activeReceipt.asStateFlow()

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun openReceiptPreview(tx: SaleTransaction) {
        _activeReceipt.value = tx
    }

    fun closeReceiptPreview() {
        _activeReceipt.value = null
    }

    fun addToCart(product: Product) {
        if (product.stockQty <= 0L) {
            _snackbarMessage.value = "Stok ${product.name} sedang habis."
            return
        }
        _cartState.update { state ->
            val currentQty = state.items[product.id] ?: 0L
            if (currentQty >= product.stockQty) {
                _snackbarMessage.value = "Stok ${product.name} tersisa ${product.stockQty} ${product.unit}."
                state
            } else {
                state.copy(items = state.items + (product.id to (currentQty + 1L)))
            }
        }
    }

    fun updateCartItemQuantity(product: Product, newQty: Long) {
        _cartState.update { state ->
            if (newQty <= 0L) {
                state.copy(items = state.items - product.id)
            } else if (newQty > product.stockQty) {
                _snackbarMessage.value = "Maksimal stok tersedia: ${product.stockQty} ${product.unit}."
                state.copy(items = state.items + (product.id to product.stockQty))
            } else {
                state.copy(items = state.items + (product.id to newQty))
            }
        }
    }

    fun clearCart() {
        _cartState.value = CartCheckoutState()
    }

    fun updateCartDiscount(value: String) {
        _cartState.update { it.copy(discountText = value.filter { ch -> ch.isDigit() }) }
    }

    fun updatePaidAmount(value: String) {
        _cartState.update { it.copy(paidAmountText = value.filter { ch -> ch.isDigit() }) }
    }

    fun updatePaymentMethod(method: PaymentMethod) {
        _cartState.update { it.copy(paymentMethod = method) }
    }

    fun updateCustomerInfo(name: String, phone: String) {
        _cartState.update { it.copy(customerName = name, customerPhone = phone) }
    }

    fun updateDeliveryPin(address: String, lat: Double?, lng: Double?) {
        _cartState.update {
            it.copy(
                deliveryAddress = address,
                deliveryLat = lat,
                deliveryLng = lng
            )
        }
    }

    fun resolveCartItems(products: List<Product>, itemsMap: Map<String, Long>): List<CartItem> {
        val byId = products.associateBy { it.id }
        return itemsMap.mapNotNull { (id, qty) ->
            val prod = byId[id] ?: return@mapNotNull null
            if (qty <= 0L) null else CartItem(prod, qty)
        }
    }

    fun submitCheckout(products: List<Product>, onSuccessCloseSheet: () -> Unit) {
        val currentCart = _cartState.value
        val resolvedItems = resolveCartItems(products, currentCart.items)
        if (resolvedItems.isEmpty()) {
            _snackbarMessage.value = "Keranjang belanja masih kosong."
            return
        }
        val subtotal = resolvedItems.sumOf { it.lineTotal }
        val discount = currentCart.discountText.toLongOrNull() ?: 0L
        val total = (subtotal - discount.coerceIn(0L, subtotal)).coerceAtLeast(0L)
        val paid = if (currentCart.paymentMethod != PaymentMethod.TUNAI && currentCart.paidAmountText.isBlank()) {
            total
        } else {
            currentCart.paidAmountText.toLongOrNull() ?: 0L
        }

        if (paid < total) {
            _snackbarMessage.value = "Nominal bayar kurang dari total tagihan."
            return
        }

        viewModelScope.launch {
            _cartState.update { it.copy(isSubmitting = true) }
            val result = repository.completeSaleCheckout(
                receiptNumber = generateReceiptNumber(),
                cartItems = resolvedItems,
                discount = discount,
                paidAmount = paid,
                paymentMethod = currentCart.paymentMethod,
                customerName = currentCart.customerName,
                customerPhone = currentCart.customerPhone,
                deliveryAddress = currentCart.deliveryAddress,
                deliveryLat = currentCart.deliveryLat,
                deliveryLng = currentCart.deliveryLng
            )
            result.onSuccess { tx ->
                _cartState.value = CartCheckoutState()
                onSuccessCloseSheet()
                _activeReceipt.value = tx
                _snackbarMessage.value = "Transaksi ${tx.receiptNumber} berhasil disimpan."
            }.onFailure { err ->
                _cartState.update { it.copy(isSubmitting = false) }
                _snackbarMessage.value = err.localizedMessage ?: "Gagal memproses transaksi."
            }
        }
    }

    fun saveProduct(
        existingProduct: Product?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        costPrice: Long,
        sellingPrice: Long,
        stockQty: Long,
        minStockAlert: Long,
        photoBase64: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.saveProduct(
                existingProduct = existingProduct,
                name = name,
                sku = sku,
                category = category,
                unit = unit,
                costPrice = costPrice,
                sellingPrice = sellingPrice,
                stockQty = stockQty,
                minStockAlert = minStockAlert,
                photoBase64 = photoBase64
            )
            res.onSuccess {
                _snackbarMessage.value = if (existingProduct == null) {
                    "Produk \"$name\" berhasil ditambahkan."
                } else {
                    "Produk \"$name\" berhasil diperbarui."
                }
                onDone()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menyimpan produk."
            }
        }
    }

    fun updateProductPricing(productId: String, name: String, costPrice: Long, sellingPrice: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.updateProductPricing(productId, costPrice, sellingPrice)
                .onSuccess {
                    _snackbarMessage.value = "Harga \"$name\" diperbarui."
                    onDone()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Gagal memperbarui harga."
                }
        }
    }

    fun adjustStock(product: Product, type: MovementType, qty: Long, note: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.adjustProductStock(product, type, qty, note)
                .onSuccess {
                    _snackbarMessage.value = "Stok \"${product.name}\" berhasil diperbarui."
                    onDone()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Gagal mengubah stok."
                }
        }
    }

    fun deleteProduct(product: Product, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteProduct(product.id)
                .onSuccess {
                    _cartState.update { it.copy(items = it.items - product.id) }
                    _snackbarMessage.value = "Produk \"${product.name}\" dihapus."
                    onDone()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Gagal menghapus produk."
                }
        }
    }

    fun saveStoreProfile(profile: StoreProfile, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveStoreProfile(profile)
                .onSuccess {
                    _snackbarMessage.value = "Pengaturan toko tersimpan."
                    onDone()
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Gagal menyimpan pengaturan toko."
                }
        }
    }

    fun voidTransaction(tx: SaleTransaction) {
        viewModelScope.launch {
            repository.voidTransaction(tx.id)
                .onSuccess {
                    _snackbarMessage.value = "Nota ${tx.receiptNumber} dibatalkan."
                    if (_activeReceipt.value?.id == tx.id) {
                        _activeReceipt.value = tx.copy(status = "VOID")
                    }
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Gagal membatalkan nota."
                }
        }
    }

    private companion object {
        const val TAG = "CampCleanerVM"
    }
}
