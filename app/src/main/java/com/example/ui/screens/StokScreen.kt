package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MovementType
import com.example.data.model.Product
import com.example.data.model.StockMovement
import com.example.data.model.StockStatus
import com.example.data.model.UiState
import com.example.ui.components.ProductEditorSheet
import com.example.ui.components.ProductPhoto
import com.example.ui.components.StockInputSheet
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.formatRupiah
import com.example.util.formatTimestampId

private enum class StockFilter(val label: String) {
    ALL("Semua"),
    LOW("Stok Menipis"),
    OUT("Habis")
}

@Composable
fun StokScreen(
    productsState: UiState<List<Product>>,
    movementsState: UiState<List<StockMovement>>,
    onSaveProduct: (
        existing: Product?,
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
    ) -> Unit,
    onDeleteProduct: (Product, () -> Unit) -> Unit,
    onAdjustStock: (Product, MovementType, Long, String, () -> Unit) -> Unit
) {
    var activeSegment by remember { mutableIntStateOf(0) } // 0 = Data Stok, 1 = Riwayat Mutasi
    var searchQuery by remember { mutableStateOf("") }
    var stockFilter by remember { mutableStateOf(StockFilter.ALL) }

    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showCreateProductSheet by remember { mutableStateOf(false) }
    var stockInputTarget by remember { mutableStateOf<Product?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                SegmentedButton(
                    selected = activeSegment == 0,
                    onClick = { activeSegment = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp)) }
                ) {
                    Text("Data Stok")
                }
                SegmentedButton(
                    selected = activeSegment == 1,
                    onClick = { activeSegment = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp)) }
                ) {
                    Text("Riwayat Mutasi")
                }
            }

            if (activeSegment == 0) {
                when (productsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(productsState.message, color = MaterialTheme.colorScheme.error)
                    }
                    is UiState.Success -> {
                        val products = productsState.data
                        val totalUnits = remember(products) { products.sumOf { it.stockQty } }
                        val lowOrOutCount = remember(products) {
                            products.count { it.stockStatus != StockStatus.AVAILABLE }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StockKpiCard("Total SKU", "${products.size}", Modifier.weight(1f))
                            StockKpiCard("Total Unit", "$totalUnits", Modifier.weight(1f))
                            StockKpiCard(
                                title = "Perlu Restok",
                                value = "$lowOrOutCount",
                                modifier = Modifier.weight(1f),
                                highlightWarn = lowOrOutCount > 0
                            )
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari nama produk atau SKU...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Hapus pencarian")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag("stok_search_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StockFilter.entries.forEach { f ->
                                FilterChip(
                                    selected = stockFilter == f,
                                    onClick = { stockFilter = f },
                                    label = { Text(f.label) }
                                )
                            }
                        }

                        val filtered = remember(products, searchQuery, stockFilter) {
                            val q = searchQuery.trim().lowercase()
                            products.filter { prod ->
                                val matchesFilter = when (stockFilter) {
                                    StockFilter.ALL -> true
                                    StockFilter.LOW -> prod.stockStatus == StockStatus.LOW_STOCK
                                    StockFilter.OUT -> prod.stockStatus == StockStatus.OUT_OF_STOCK
                                }
                                val matchesQuery = q.isEmpty() ||
                                    prod.name.lowercase().contains(q) ||
                                    prod.sku.lowercase().contains(q)
                                matchesFilter && matchesQuery
                            }
                        }

                        if (products.isEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text("Data Stok Masih Kosong", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Tambahkan produk pertama lengkap dengan foto, harga jual, dan jumlah stok awal.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                Button(
                                    onClick = { showCreateProductSheet = true },
                                    modifier = Modifier.testTag("empty_add_product_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tambah Produk Pertama")
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filtered, key = { it.id }) { product ->
                                    StockProductRowCard(
                                        product = product,
                                        onInputStock = { stockInputTarget = product },
                                        onEditProduct = { editingProduct = product }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                when (movementsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(movementsState.message, color = MaterialTheme.colorScheme.error)
                    }
                    is UiState.Success -> {
                        val movements = movementsState.data
                        if (movements.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Belum ada riwayat mutasi stok.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(movements, key = { it.id }) { mov ->
                                    StockMovementCard(mov)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeSegment == 0) {
            ExtendedFloatingActionButton(
                onClick = { showCreateProductSheet = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = "Tambah produk") },
                text = { Text("Produk Baru") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_product_fab")
            )
        }
    }

    if (showCreateProductSheet) {
        ProductEditorSheet(
            existingProduct = null,
            onDismiss = { showCreateProductSheet = false },
            onSave = { name, sku, cat, unit, cost, sell, stock, minAlert, photo ->
                onSaveProduct(null, name, sku, cat, unit, cost, sell, stock, minAlert, photo) {
                    showCreateProductSheet = false
                }
            }
        )
    }

    editingProduct?.let { target ->
        ProductEditorSheet(
            existingProduct = target,
            onDismiss = { editingProduct = null },
            onSave = { name, sku, cat, unit, cost, sell, stock, minAlert, photo ->
                onSaveProduct(target, name, sku, cat, unit, cost, sell, stock, minAlert, photo) {
                    editingProduct = null
                }
            },
            onDelete = {
                onDeleteProduct(target) { editingProduct = null }
            }
        )
    }

    stockInputTarget?.let { target ->
        StockInputSheet(
            product = target,
            onDismiss = { stockInputTarget = null },
            onConfirm = { type, qty, note ->
                onAdjustStock(target, type, qty, note) {
                    stockInputTarget = null
                }
            }
        )
    }
}

@Composable
private fun StockKpiCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    highlightWarn: Boolean = false
) {
    Surface(
        color = if (highlightWarn) AmberContainer else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlightWarn) AmberWarn else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = if (highlightWarn) AmberWarn else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun StockProductRowCard(
    product: Product,
    onInputStock: () -> Unit,
    onEditProduct: () -> Unit
) {
    val (bg, fg) = when (product.stockStatus) {
        StockStatus.AVAILABLE -> EmeraldContainer to EmeraldSafe
        StockStatus.LOW_STOCK -> AmberContainer to AmberWarn
        StockStatus.OUT_OF_STOCK -> CoralContainer to CoralDanger
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stok_item_card_${product.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProductPhoto(
                    photoBase64 = product.photoBase64,
                    contentDescription = product.name,
                    size = 62.dp,
                    cornerRadius = 12.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            product.category,
                            product.sku.takeIf { it.isNotBlank() }
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Jual: ${formatRupiah(product.sellingPrice)}  |  Modal: ${formatRupiah(product.costPrice)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(color = bg, shape = RoundedCornerShape(10.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${product.stockQty}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                        Text(
                            text = product.unit,
                            style = MaterialTheme.typography.labelSmall,
                            color = fg
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onInputStock,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("input_stok_button_${product.id}")
                ) {
                    Icon(Icons.Rounded.AddBox, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Input Stok")
                }
                FilledTonalButton(
                    onClick = onEditProduct,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("edit_product_button_${product.id}")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit & Foto")
                }
            }
        }
    }
}

@Composable
private fun StockMovementCard(mov: StockMovement) {
    val isPositive = mov.quantityDelta >= 0
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(mov.productName, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${mov.parsedType.label} • ${mov.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${formatTimestampId(mov.createdAt)} • Stok: ${mov.stockBefore} → ${mov.stockAfter}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                color = if (isPositive) EmeraldContainer else CoralContainer,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = if (isPositive) "+${mov.quantityDelta}" else "${mov.quantityDelta}",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (isPositive) EmeraldSafe else CoralDanger,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
