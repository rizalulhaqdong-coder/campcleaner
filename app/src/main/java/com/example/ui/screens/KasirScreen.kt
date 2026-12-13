package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CartItem
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.StockStatus
import com.example.data.model.UiState
import com.example.ui.components.MapPinPickerSheet
import com.example.ui.components.ProductPhoto
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.CartCheckoutState
import com.example.util.formatCoordText
import com.example.util.formatRupiah

@Composable
fun KasirScreen(
    productsState: UiState<List<Product>>,
    cartState: CartCheckoutState,
    resolvedCartItems: List<CartItem>,
    onAddToCart: (Product) -> Unit,
    onUpdateCartQty: (Product, Long) -> Unit,
    onClearCart: () -> Unit,
    onDiscountChange: (String) -> Unit,
    onPaidAmountChange: (String) -> Unit,
    onPaymentMethodChange: (PaymentMethod) -> Unit,
    onCustomerInfoChange: (String, String) -> Unit,
    onDeliveryPinChange: (String, Double?, Double?) -> Unit,
    onSubmitCheckout: (List<Product>, () -> Unit) -> Unit,
    onNavigateToStok: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Semua") }
    var showCheckoutSheet by remember { mutableStateOf(false) }

    when (productsState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = productsState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        is UiState.Success -> {
            val products = productsState.data
            val categories = remember(products) {
                listOf("Semua") + products.map { it.category }.distinct().sorted()
            }
            val filtered = remember(products, searchQuery, selectedCategory) {
                val q = searchQuery.trim().lowercase()
                products.filter { prod ->
                    val catMatch = selectedCategory == "Semua" || prod.category == selectedCategory
                    val qMatch = q.isEmpty() ||
                        prod.name.lowercase().contains(q) ||
                        prod.sku.lowercase().contains(q)
                    catMatch && qMatch
                }
            }

            val totalCartCount = resolvedCartItems.sumOf { it.quantity }
            val subtotal = resolvedCartItems.sumOf { it.lineTotal }
            val discount = cartState.discountText.toLongOrNull()?.coerceIn(0L, subtotal) ?: 0L
            val grandTotal = (subtotal - discount).coerceAtLeast(0L)

            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari produk atau SKU...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Bersihkan pencarian")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("kasir_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }

                    if (products.isEmpty()) {
                        EmptyKasirState(onNavigateToStok = onNavigateToStok)
                    } else if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tidak ada produk yang cocok dengan pencarian.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 160.dp),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = if (totalCartCount > 0) 96.dp else 16.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { product ->
                                val inCartQty = cartState.items[product.id] ?: 0L
                                PosProductCard(
                                    product = product,
                                    inCartQty = inCartQty,
                                    onTap = { onAddToCart(product) }
                                )
                            }
                        }
                    }
                }

                // Floating Cart Bar
                AnimatedVisibility(
                    visible = totalCartCount > 0,
                    enter = slideInVertically { it },
                    exit = slideOutVertically { it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCheckoutSheet = true }
                            .testTag("open_cart_checkout_bar")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ShoppingCart,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "$totalCartCount",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = JetBrainsMonoFamily,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Total Keranjang",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = formatRupiah(grandTotal),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "Bayar →",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                if (showCheckoutSheet) {
                    CartCheckoutSheet(
                        cartState = cartState,
                        cartItems = resolvedCartItems,
                        onDismiss = { showCheckoutSheet = false },
                        onUpdateQty = onUpdateCartQty,
                        onClearCart = {
                            onClearCart()
                            showCheckoutSheet = false
                        },
                        onDiscountChange = onDiscountChange,
                        onPaidAmountChange = onPaidAmountChange,
                        onPaymentMethodChange = onPaymentMethodChange,
                        onCustomerInfoChange = onCustomerInfoChange,
                        onDeliveryPinChange = onDeliveryPinChange,
                        onSubmit = {
                            onSubmitCheckout(products) { showCheckoutSheet = false }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PosProductCard(
    product: Product,
    inCartQty: Long,
    onTap: () -> Unit
) {
    val isOutOfStock = product.stockQty <= 0L
    val borderStroke = if (inCartQty > 0L) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    }

    Card(
        onClick = onTap,
        enabled = !isOutOfStock,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        border = borderStroke,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pos_product_card_${product.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                ProductPhoto(
                    photoBase64 = product.photoBase64,
                    contentDescription = product.name,
                    size = 60.dp,
                    cornerRadius = 12.dp
                )
                if (inCartQty > 0L) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${inCartQty}x",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = product.category,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = formatRupiah(product.sellingPrice),
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            val (badgeBg, badgeText) = when (product.stockStatus) {
                StockStatus.AVAILABLE -> EmeraldContainer to EmeraldSafe
                StockStatus.LOW_STOCK -> AmberContainer to AmberWarn
                StockStatus.OUT_OF_STOCK -> CoralContainer to CoralDanger
            }
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (isOutOfStock) "Stok Habis" else "Stok: ${product.stockQty} ${product.unit}",
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartCheckoutSheet(
    cartState: CartCheckoutState,
    cartItems: List<CartItem>,
    onDismiss: () -> Unit,
    onUpdateQty: (Product, Long) -> Unit,
    onClearCart: () -> Unit,
    onDiscountChange: (String) -> Unit,
    onPaidAmountChange: (String) -> Unit,
    onPaymentMethodChange: (PaymentMethod) -> Unit,
    onCustomerInfoChange: (String, String) -> Unit,
    onDeliveryPinChange: (String, Double?, Double?) -> Unit,
    onSubmit: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDeliveryMapPicker by remember { mutableStateOf(false) }

    val subtotal = cartItems.sumOf { it.lineTotal }
    val discount = cartState.discountText.toLongOrNull()?.coerceIn(0L, subtotal) ?: 0L
    val grandTotal = (subtotal - discount).coerceAtLeast(0L)
    val effectivePaid = if (cartState.paymentMethod != PaymentMethod.TUNAI && cartState.paidAmountText.isBlank()) {
        grandTotal
    } else {
        cartState.paidAmountText.toLongOrNull() ?: 0L
    }
    val change = (effectivePaid - grandTotal).coerceAtLeast(0L)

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
                Text("Keranjang & Pembayaran", style = MaterialTheme.typography.titleLarge)
                Row {
                    TextButton(onClick = onClearCart) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kosongkan")
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup keranjang")
                    }
                }
            }

            cartItems.forEach { item ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProductPhoto(
                            photoBase64 = item.product.photoBase64,
                            contentDescription = item.product.name,
                            size = 44.dp,
                            cornerRadius = 10.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.product.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${formatRupiah(item.product.sellingPrice)} / ${item.product.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onUpdateQty(item.product, item.quantity - 1L) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Kurangi")
                            }
                            Text(
                                text = "${item.quantity}",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFamily,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { onUpdateQty(item.product, item.quantity + 1L) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Tambah")
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = cartState.discountText,
                onValueChange = onDiscountChange,
                label = { Text("Diskon (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_discount_input")
            )

            HorizontalDivider()

            Text("Data Pelanggan & Pengiriman (Opsional)", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = cartState.customerName,
                    onValueChange = { onCustomerInfoChange(it, cartState.customerPhone) },
                    label = { Text("Nama Pelanggan") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("checkout_customer_name_input")
                )
                OutlinedTextField(
                    value = cartState.customerPhone,
                    onValueChange = { onCustomerInfoChange(cartState.customerName, it) },
                    label = { Text("No. HP / WA") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("checkout_customer_phone_input")
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDeliveryMapPicker = true }
                    .testTag("checkout_pin_delivery_button")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = if (cartState.deliveryAddress.isNotBlank()) cartState.deliveryAddress else "Pin Alamat Pengiriman di Google Maps",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val coord = formatCoordText(cartState.deliveryLat, cartState.deliveryLng)
                            if (coord != null) {
                                Text("Koordinat: $coord", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Text("Pilih Peta", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }

            HorizontalDivider()

            Text("Metode Pembayaran", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentMethod.entries.forEach { method ->
                    FilterChip(
                        selected = cartState.paymentMethod == method,
                        onClick = { onPaymentMethodChange(method) },
                        label = { Text(method.label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = cartState.paidAmountText,
                onValueChange = onPaidAmountChange,
                label = {
                    Text(
                        if (cartState.paymentMethod == PaymentMethod.TUNAI) "Nominal Tunai Diterima (Rp) *"
                        else "Nominal Bayar (Kosongkan = Pas ${formatRupiah(grandTotal)})"
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_paid_amount_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { onPaidAmountChange(grandTotal.toString()) }) {
                    Text("Uang Pas")
                }
                listOf(20_000L, 50_000L, 100_000L, 200_000L).forEach { nominal ->
                    if (nominal >= grandTotal) {
                        OutlinedButton(onClick = { onPaidAmountChange(nominal.toString()) }) {
                            Text(formatRupiah(nominal))
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal", style = MaterialTheme.typography.bodyMedium)
                        Text(formatRupiah(subtotal), fontFamily = JetBrainsMonoFamily)
                    }
                    if (discount > 0L) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Diskon", style = MaterialTheme.typography.bodyMedium)
                            Text("-${formatRupiah(discount)}", fontFamily = JetBrainsMonoFamily)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Tagihan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = formatRupiah(grandTotal),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Kembalian", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = formatRupiah(change),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = EmeraldSafe
                        )
                    }
                }
            }

            Button(
                onClick = onSubmit,
                enabled = !cartState.isSubmitting && effectivePaid >= grandTotal,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_checkout_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (cartState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Bayar & Tampilkan Nota", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    if (showDeliveryMapPicker) {
        MapPinPickerSheet(
            title = "Pin Alamat Pengiriman Pelanggan",
            initialAddress = cartState.deliveryAddress,
            initialLat = cartState.deliveryLat,
            initialLng = cartState.deliveryLng,
            onDismiss = { showDeliveryMapPicker = false },
            onConfirm = { addr, lat, lng ->
                onDeliveryPinChange(addr, lat, lng)
                showDeliveryMapPicker = false
            }
        )
    }
}

@Composable
private fun EmptyKasirState(onNavigateToStok: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PointOfSale,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("Belum Ada Produk di Katalog", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Tambahkan produk atau layanan Camp Cleaner terlebih dahulu melalui menu Stok agar siap ditransaksikan di kasir.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onNavigateToStok, modifier = Modifier.testTag("empty_kasir_go_stok_button")) {
            Text("Buka Menu Stok & Produk")
        }
    }
}
