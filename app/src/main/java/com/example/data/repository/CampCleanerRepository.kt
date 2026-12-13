package com.example.data.repository

import com.example.data.model.CartItem
import com.example.data.model.MovementType
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.SaleTransaction
import com.example.data.model.StockMovement
import com.example.data.model.StoreProfile
import com.example.data.model.TransactionLineItem
import com.example.data.model.TransactionStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CampCleanerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeStoreProfile(userId: String): Flow<StoreProfile> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna berubah." }
        val docRef = userDoc(uid).collection("settings").document("store")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(StoreProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: StoreProfile(userId = uid)
                    } else {
                        StoreProfile(userId = uid)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeProducts(userId: String): Flow<List<Product>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna berubah." }
        val colRef = userDoc(uid).collection("products")
        emitAll(
            colRef.orderBy("name", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeStockMovements(userId: String): Flow<List<StockMovement>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna berubah." }
        val colRef = userDoc(uid).collection("stock_movements")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StockMovement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<SaleTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna berubah." }
        val colRef = userDoc(uid).collection("transactions")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SaleTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveStoreProfile(profile: StoreProfile): Result<Unit> {
        var path = "users/unknown/settings/store"
        return try {
            val uid = requireUserId()
            val cleanName = profile.storeName.trim().ifBlank { "Camp Cleaner" }.take(60)
            val cleanPhone = profile.phone.trim().take(30)
            val cleanAddress = profile.addressText.trim().take(250)
            val cleanFooter = profile.receiptFooter.trim().take(200)
            val cleanPrinterName = profile.printerName.trim().take(80)
            val cleanPrinterAddress = profile.printerAddress.trim().take(40)

            val docRef = userDoc(uid).collection("settings").document("store")
            path = docRef.path
            val existingSnap = docRef.get().await()

            if (!existingSnap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "storeName" to cleanName,
                    "phone" to cleanPhone,
                    "addressText" to cleanAddress,
                    "receiptFooter" to cleanFooter,
                    "printerName" to cleanPrinterName,
                    "printerAddress" to cleanPrinterAddress,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profile.storeLat?.let { payload["storeLat"] = it }
                profile.storeLng?.let { payload["storeLng"] = it }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "storeName" to cleanName,
                    "phone" to cleanPhone,
                    "addressText" to cleanAddress,
                    "receiptFooter" to cleanFooter,
                    "printerName" to cleanPrinterName,
                    "printerAddress" to cleanPrinterAddress,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (profile.storeLat != null && profile.storeLng != null) {
                    updates["storeLat"] = profile.storeLat
                    updates["storeLng"] = profile.storeLng
                } else {
                    if (existingSnap.contains("storeLat")) updates["storeLat"] = FieldValue.delete()
                    if (existingSnap.contains("storeLng")) updates["storeLng"] = FieldValue.delete()
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProduct(
        existingProduct: Product?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        costPrice: Long,
        sellingPrice: Long,
        stockQty: Long,
        minStockAlert: Long,
        photoBase64: String?
    ): Result<String> {
        var path = "users/unknown/products"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Nama produk wajib diisi." }
            val cleanSku = sku.trim().take(40)
            val cleanCat = category.trim().ifBlank { "Pembersih" }.take(40)
            val cleanUnit = unit.trim().ifBlank { "pcs" }.take(20)
            val safeCost = costPrice.coerceIn(0L, 100_000_000L)
            val safeSell = sellingPrice.coerceIn(0L, 100_000_000L)
            val safeStock = stockQty.coerceIn(0L, 1_000_000L)
            val safeMin = minStockAlert.coerceIn(0L, 100_000L)
            val safePhoto = photoBase64?.takeIf { it.isNotBlank() && it.length <= 250_000 }

            val colRef = userDoc(uid).collection("products")
            if (existingProduct == null || existingProduct.id.isBlank()) {
                val docRef = colRef.document()
                path = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "name" to cleanName,
                    "sku" to cleanSku,
                    "category" to cleanCat,
                    "unit" to cleanUnit,
                    "costPrice" to safeCost,
                    "sellingPrice" to safeSell,
                    "stockQty" to safeStock,
                    "minStockAlert" to safeMin,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) {
                    payload["photoBase64"] = safePhoto
                }
                val batch = db.batch()
                batch.set(docRef, payload)
                if (safeStock > 0L) {
                    val movRef = userDoc(uid).collection("stock_movements").document()
                    batch.set(
                        movRef,
                        mapOf(
                            "userId" to uid,
                            "productId" to docRef.id,
                            "productName" to cleanName,
                            "movementType" to MovementType.IN.name,
                            "quantityDelta" to safeStock,
                            "stockBefore" to 0L,
                            "stockAfter" to safeStock,
                            "note" to "Stok awal produk baru",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
                Result.success(docRef.id)
            } else {
                val docRef = colRef.document(existingProduct.id)
                path = docRef.path
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "sku" to cleanSku,
                    "category" to cleanCat,
                    "unit" to cleanUnit,
                    "costPrice" to safeCost,
                    "sellingPrice" to safeSell,
                    "stockQty" to safeStock,
                    "minStockAlert" to safeMin,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) {
                    updates["photoBase64"] = safePhoto
                } else if (existingProduct.photoBase64 != null) {
                    updates["photoBase64"] = FieldValue.delete()
                }
                val batch = db.batch()
                batch.update(docRef, updates)
                val delta = safeStock - existingProduct.stockQty
                if (delta != 0L) {
                    val movRef = userDoc(uid).collection("stock_movements").document()
                    batch.set(
                        movRef,
                        mapOf(
                            "userId" to uid,
                            "productId" to existingProduct.id,
                            "productName" to cleanName,
                            "movementType" to MovementType.ADJUST.name,
                            "quantityDelta" to delta,
                            "stockBefore" to existingProduct.stockQty,
                            "stockAfter" to safeStock,
                            "note" to "Penyesuaian lewat edit produk",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
                Result.success(existingProduct.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProductPricing(
        productId: String,
        costPrice: Long,
        sellingPrice: Long
    ): Result<Unit> {
        var path = "users/unknown/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "ID produk tidak valid." }
            val docRef = userDoc(uid).collection("products").document(productId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "costPrice" to costPrice.coerceIn(0L, 100_000_000L),
                    "sellingPrice" to sellingPrice.coerceIn(0L, 100_000_000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustProductStock(
        product: Product,
        movementType: MovementType,
        inputQty: Long,
        note: String
    ): Result<Unit> {
        var path = "users/unknown/products/${product.id}"
        return try {
            val uid = requireUserId()
            require(product.id.isNotBlank()) { "ID produk tidak valid." }
            require(inputQty >= 0L) { "Jumlah stok tidak boleh negatif." }

            val stockBefore = product.stockQty
            val stockAfter = when (movementType) {
                MovementType.IN -> (stockBefore + inputQty).coerceAtMost(1_000_000L)
                MovementType.OUT -> {
                    require(inputQty <= stockBefore) { "Stok tidak mencukupi untuk dikurangi." }
                    stockBefore - inputQty
                }
                MovementType.ADJUST -> inputQty.coerceIn(0L, 1_000_000L)
                MovementType.SALE -> (stockBefore - inputQty).coerceAtLeast(0L)
            }
            val delta = stockAfter - stockBefore

            val prodRef = userDoc(uid).collection("products").document(product.id)
            path = prodRef.path
            val movRef = userDoc(uid).collection("stock_movements").document()

            val batch = db.batch()
            batch.update(
                prodRef,
                mapOf(
                    "stockQty" to stockAfter,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                movRef,
                mapOf(
                    "userId" to uid,
                    "productId" to product.id,
                    "productName" to product.name.take(80),
                    "movementType" to movementType.name,
                    "quantityDelta" to delta,
                    "stockBefore" to stockBefore,
                    "stockAfter" to stockAfter,
                    "note" to note.trim().ifBlank { movementType.label }.take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        var path = "users/unknown/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "ID produk tidak valid." }
            val docRef = userDoc(uid).collection("products").document(productId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun completeSaleCheckout(
        receiptNumber: String,
        cartItems: List<CartItem>,
        discount: Long,
        paidAmount: Long,
        paymentMethod: PaymentMethod,
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        deliveryLat: Double?,
        deliveryLng: Double?
    ): Result<SaleTransaction> {
        var path = "users/unknown/transactions"
        return try {
            val uid = requireUserId()
            require(cartItems.isNotEmpty()) { "Keranjang belanja masih kosong." }
            require(cartItems.size <= 50) { "Maksimal 50 jenis item per transaksi." }

            val subtotal = cartItems.sumOf { it.lineTotal }
            val safeDiscount = discount.coerceIn(0L, subtotal)
            val totalAmount = (subtotal - safeDiscount).coerceAtLeast(0L)
            val safePaid = paidAmount.coerceIn(0L, 1_000_000_000L)
            require(safePaid >= totalAmount) { "Nominal pembayaran kurang dari total tagihan." }
            val changeAmount = (safePaid - totalAmount).coerceAtLeast(0L)

            val lineItems = cartItems.map { item ->
                require(item.quantity > 0L) { "Jumlah item harus minimal 1." }
                require(item.quantity <= item.product.stockQty) {
                    "Stok ${item.product.name} tersisa ${item.product.stockQty}."
                }
                TransactionLineItem(
                    productId = item.product.id,
                    productName = item.product.name.take(80),
                    unit = item.product.unit.take(20),
                    unitPrice = item.product.sellingPrice,
                    qty = item.quantity,
                    lineTotal = item.lineTotal
                )
            }

            val txRef = userDoc(uid).collection("transactions").document()
            path = txRef.path

            val itemMaps = lineItems.map { li ->
                mapOf(
                    "productId" to li.productId,
                    "productName" to li.productName,
                    "unit" to li.unit,
                    "unitPrice" to li.unitPrice,
                    "qty" to li.qty,
                    "lineTotal" to li.lineTotal
                )
            }

            val cleanCustomerName = customerName.trim().take(80)
            val cleanCustomerPhone = customerPhone.trim().take(30)
            val cleanDeliveryAddress = deliveryAddress.trim().take(250)

            val txPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "receiptNumber" to receiptNumber.trim().take(40),
                "items" to itemMaps,
                "subtotal" to subtotal,
                "discount" to safeDiscount,
                "totalAmount" to totalAmount,
                "paidAmount" to safePaid,
                "changeAmount" to changeAmount,
                "paymentMethod" to paymentMethod.name,
                "customerName" to cleanCustomerName,
                "customerPhone" to cleanCustomerPhone,
                "deliveryAddress" to cleanDeliveryAddress,
                "status" to TransactionStatus.COMPLETED.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (deliveryLat != null && deliveryLng != null) {
                txPayload["deliveryLat"] = deliveryLat
                txPayload["deliveryLng"] = deliveryLng
            }

            val batch = db.batch()
            batch.set(txRef, txPayload)

            cartItems.forEach { cartItem ->
                val prodRef = userDoc(uid).collection("products").document(cartItem.product.id)
                batch.update(
                    prodRef,
                    mapOf(
                        "stockQty" to FieldValue.increment(-cartItem.quantity),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val movRef = userDoc(uid).collection("stock_movements").document()
                batch.set(
                    movRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to cartItem.product.id,
                        "productName" to cartItem.product.name.take(80),
                        "movementType" to MovementType.SALE.name,
                        "quantityDelta" to -cartItem.quantity,
                        "stockBefore" to cartItem.product.stockQty,
                        "stockAfter" to (cartItem.product.stockQty - cartItem.quantity).coerceAtLeast(0L),
                        "note" to "Penjualan $receiptNumber",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()

            val createdTx = SaleTransaction(
                id = txRef.id,
                userId = uid,
                receiptNumber = receiptNumber,
                items = lineItems,
                subtotal = subtotal,
                discount = safeDiscount,
                totalAmount = totalAmount,
                paidAmount = safePaid,
                changeAmount = changeAmount,
                paymentMethod = paymentMethod.name,
                customerName = cleanCustomerName,
                customerPhone = cleanCustomerPhone,
                deliveryAddress = cleanDeliveryAddress,
                deliveryLat = deliveryLat,
                deliveryLng = deliveryLng,
                status = TransactionStatus.COMPLETED.name,
                createdAt = com.google.firebase.Timestamp.now(),
                updatedAt = com.google.firebase.Timestamp.now()
            )
            Result.success(createdTx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun voidTransaction(transactionId: String): Result<Unit> {
        var path = "users/unknown/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            val docRef = userDoc(uid).collection("transactions").document(transactionId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to TransactionStatus.VOID.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
