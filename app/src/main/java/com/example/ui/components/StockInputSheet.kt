package com.example.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.model.MovementType
import com.example.data.model.Product
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockInputSheet(
    product: Product,
    onDismiss: () -> Unit,
    onConfirm: (type: MovementType, qty: Long, note: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedType by remember { mutableStateOf(MovementType.IN) }
    var qtyText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val inputQty = qtyText.toLongOrNull() ?: 0L
    val projectedAfter = when (selectedType) {
        MovementType.IN -> product.stockQty + inputQty
        MovementType.OUT -> (product.stockQty - inputQty).coerceAtLeast(0L)
        MovementType.ADJUST -> inputQty
        MovementType.SALE -> (product.stockQty - inputQty).coerceAtLeast(0L)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Input Stok Barang",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(MovementType.IN, MovementType.OUT, MovementType.ADJUST).forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = {
                            selectedType = type
                            errorMsg = null
                        },
                        label = {
                            Text(
                                when (type) {
                                    MovementType.IN -> "Stok Masuk"
                                    MovementType.OUT -> "Stok Keluar"
                                    MovementType.ADJUST -> "Opname"
                                    else -> type.label
                                }
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = qtyText,
                onValueChange = {
                    qtyText = it.filter(Char::isDigit)
                    errorMsg = null
                },
                label = {
                    Text(
                        when (selectedType) {
                            MovementType.IN -> "Jumlah Penambahan (${product.unit})"
                            MovementType.OUT -> "Jumlah Pengurangan (${product.unit})"
                            MovementType.ADJUST -> "Stok Fisik Terbaru (${product.unit})"
                            else -> "Jumlah"
                        }
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stock_input_qty")
            )

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Stok Sekarang", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = "${product.stockQty} ${product.unit}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily
                        )
                    }
                    Text("→", style = MaterialTheme.typography.titleLarge)
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Stok Setelah Simpan", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = "$projectedAfter ${product.unit}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Catatan Mutasi (Opsional)") },
                placeholder = { Text("Contoh: Restok dari supplier / barang rusak") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stock_input_note")
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val qty = qtyText.toLongOrNull()
                    if (qty == null) {
                        errorMsg = "Masukkan jumlah stok terlebih dahulu."
                        return@Button
                    }
                    if (selectedType != MovementType.ADJUST && qty <= 0L) {
                        errorMsg = "Jumlah harus lebih dari 0."
                        return@Button
                    }
                    if (selectedType == MovementType.OUT && qty > product.stockQty) {
                        errorMsg = "Stok keluar tidak boleh melebihi stok saat ini (${product.stockQty})."
                        return@Button
                    }
                    onConfirm(selectedType, qty, note.trim())
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_stock_input_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Simpan Perubahan Stok")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
