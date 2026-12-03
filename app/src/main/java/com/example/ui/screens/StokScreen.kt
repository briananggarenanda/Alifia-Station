package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.FormatUtils
import com.example.data.local.ProductEntity
import com.example.ui.components.AlifiaCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalAlifiaColors
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall
import com.example.viewmodel.AlifiaUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StokScreen(
    state: AlifiaUiState,
    onAdjustStock: (String, Int) -> Unit,
    onSetStock: (String, Int) -> Unit,
    onSaveProduct: (String?, String, String, Long, Long, Int, String, Long, String, Long) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalAlifiaColors.current
    var search by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("Semua") }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var stockDialogProduct by remember { mutableStateOf<ProductEntity?>(null) }

    val zeroStockCount = remember(state.products) { state.products.count { it.stock == 0 } }
    val totalUnits = remember(state.products) { state.products.sumOf { it.stock } }
    val totalModal = remember(state.products) { state.products.sumOf { it.buyPrice * it.stock } }
    val productMap = remember(state.products) { state.products.associateBy { it.id } }

    val filtered = remember(state.products, search, filterMode) {
        state.products.filter { p ->
            val matchFilter = when (filterMode) {
                "Stok 0" -> p.stock == 0
                "Tersedia" -> p.stock > 0
                "Makanan", "Minuman", "Snack & Lainnya", "Bahan Add-on" -> p.category == filterMode
                else -> true
            }
            val matchSearch = search.isBlank() ||
                p.name.contains(search, ignoreCase = true) ||
                p.addonName.contains(search, ignoreCase = true)
            matchFilter && matchSearch
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 90.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(
                    title = "Stok & SO",
                    subtitle = "Ketuk angka stok untuk opname fisik · add-on otomatis potong bahan"
                )
            }

            item {
                AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Item", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${state.products.size}", style = MonoNumberMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Column {
                            Text("Stok 0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$zeroStockCount", style = MonoNumberMedium, color = if (zeroStockCount > 0) extra.warning else extra.success)
                        }
                        Column {
                            Text("Unit Fisik", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$totalUnits", style = MonoNumberMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Nilai Modal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(FormatUtils.formatRupiah(totalModal), style = MonoNumberMedium, color = extra.success)
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Cari nama produk, bahan add-on...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Hapus")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Semua", "Stok 0", "Tersedia", "Makanan", "Minuman", "Snack & Lainnya", "Bahan Add-on").forEach { chip ->
                        FilterChip(
                            selected = filterMode == chip,
                            onClick = { filterMode = chip },
                            label = { Text(chip) }
                        )
                    }
                }
            }

            items(filtered, key = { it.id }) { product ->
                val margin = product.sellPrice - product.buyPrice
                val linkedIngredient = productMap[product.addonIngredientProductId]

                AlifiaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stok_item_${product.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(product.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${product.category} · Beli ${FormatUtils.formatRupiah(product.buyPrice)} · Jual ${FormatUtils.formatRupiah(product.sellPrice)}",
                                    style = MonoNumberSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { editingProduct = product }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${product.name}")
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = extra.success.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Margin +${FormatUtils.formatRupiah(margin)}",
                                    style = MonoNumberSmall,
                                    color = extra.success,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (product.totalSoldQty > 0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                ) {
                                    Text(
                                        text = "Terjual ${product.totalSoldQty}x",
                                        style = MonoNumberSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (product.addonName.isNotBlank() && product.addonPrice > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (linkedIngredient != null) {
                                            Icon(
                                                Icons.Rounded.Link,
                                                contentDescription = null,
                                                modifier = Modifier.size(12.dp),
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                        Text(
                                            text = buildString {
                                                append("+${product.addonName} ${FormatUtils.formatRupiah(product.addonPrice)}")
                                                if (linkedIngredient != null) append(" → ${linkedIngredient.name}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ketuk angka untuk SO cepat",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onAdjustStock(product.id, -1) },
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Kurangi stok", modifier = Modifier.size(18.dp))
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { stockDialogProduct = product },
                                    color = if (product.stock == 0) extra.warning.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (product.stock == 0) extra.warning.copy(alpha = 0.5f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Text(
                                        text = "${product.stock}",
                                        style = MonoNumberMedium,
                                        color = if (product.stock == 0) extra.warning else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onAdjustStock(product.id, 1) },
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "Tambah stok",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateSheet = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("stok_add_product_fab"),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Tambah produk baru")
        }
    }

    if (stockDialogProduct != null) {
        val target = stockDialogProduct!!
        var input by remember(target.id) { mutableStateOf(target.stock.toString()) }
        AlertDialog(
            onDismissRequest = { stockDialogProduct = null },
            icon = { Icon(Icons.Rounded.Inventory2, contentDescription = null) },
            title = { Text("Stock Opname (SO) Fisik") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(target.name, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it.filter { c -> c.isDigit() } },
                        label = { Text("Jumlah Stok Fisik") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetStock(target.id, input.toIntOrNull() ?: 0)
                    stockDialogProduct = null
                }) { Text("Simpan SO") }
            },
            dismissButton = {
                TextButton(onClick = { stockDialogProduct = null }) { Text("Batal") }
            }
        )
    }

    if (showCreateSheet || editingProduct != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                showCreateSheet = false
                editingProduct = null
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            ProductEditorSheet(
                existing = editingProduct,
                allProducts = state.products,
                onSave = { name, cat, buy, sell, stock, addonName, addonPrice, ingId, ingCost ->
                    onSaveProduct(editingProduct?.id, name, cat, buy, sell, stock, addonName, addonPrice, ingId, ingCost)
                    showCreateSheet = false
                    editingProduct = null
                },
                onDelete = editingProduct?.let { prod ->
                    {
                        onDeleteProduct(prod)
                        editingProduct = null
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductEditorSheet(
    existing: ProductEntity?,
    allProducts: List<ProductEntity>,
    onSave: (String, String, Long, Long, Int, String, Long, String, Long) -> Unit,
    onDelete: (() -> Unit)?
) {
    val extra = LocalAlifiaColors.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Minuman") }
    var buyText by remember { mutableStateOf((existing?.buyPrice ?: 0L).toString()) }
    var sellText by remember { mutableStateOf((existing?.sellPrice ?: 0L).toString()) }
    var stockText by remember { mutableStateOf((existing?.stock ?: 0).toString()) }
    var addonName by remember { mutableStateOf(existing?.addonName ?: "") }
    var addonPriceText by remember { mutableStateOf(if ((existing?.addonPrice ?: 0L) > 0L) existing!!.addonPrice.toString() else "") }
    var addonIngredientId by remember { mutableStateOf(existing?.addonIngredientProductId ?: "") }
    var addonCostText by remember { mutableStateOf(if ((existing?.addonCostPrice ?: 0L) > 0L) existing!!.addonCostPrice.toString() else "") }

    val candidateIngredients = remember(allProducts, existing) {
        allProducts.filter { it.id != existing?.id && (it.category == "Bahan Add-on" || it.id == addonIngredientId) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (existing == null) "Tambah Produk Baru" else "Edit Produk",
            style = MaterialTheme.typography.headlineSmall
        )

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Produk") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Makanan", "Minuman", "Snack & Lainnya", "Bahan Add-on").forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = buyText,
                onValueChange = { buyText = it.filter { c -> c.isDigit() } },
                label = { Text("Harga Beli (HPP)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            )
            OutlinedTextField(
                value = sellText,
                onValueChange = { sellText = it.filter { c -> c.isDigit() } },
                label = { Text("Harga Jual") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            )
        }

        OutlinedTextField(
            value = stockText,
            onValueChange = { stockText = it.filter { c -> c.isDigit() } },
            label = { Text("Stok Fisik Saat Ini") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        Text("Add-on & Koneksi Stok Bahan", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = addonName,
                onValueChange = { addonName = it },
                label = { Text("Nama Add-on") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            )
            OutlinedTextField(
                value = addonPriceText,
                onValueChange = { addonPriceText = it.filter { c -> c.isDigit() } },
                label = { Text("Harga Jual Add-on") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            )
        }

        if (addonName.isNotBlank()) {
            OutlinedTextField(
                value = addonCostText,
                onValueChange = { addonCostText = it.filter { c -> c.isDigit() } },
                label = { Text("Modal / HPP Add-on (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            Text("Potong Stok Bahan Otomatis Saat Terjual:", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = addonIngredientId.isBlank(),
                    onClick = { addonIngredientId = "" },
                    label = { Text("Tidak terhubung") }
                )
                candidateIngredients.forEach { ing ->
                    FilterChip(
                        selected = addonIngredientId == ing.id,
                        onClick = {
                            addonIngredientId = ing.id
                            if (addonCostText.isBlank()) addonCostText = ing.buyPrice.toString()
                        },
                        label = { Text("${ing.name} (Stok ${ing.stock})") }
                    )
                }
            }
        }

        Button(
            onClick = {
                onSave(
                    name,
                    category,
                    buyText.toLongOrNull() ?: 0L,
                    sellText.toLongOrNull() ?: 0L,
                    stockText.toIntOrNull() ?: 0,
                    addonName,
                    addonPriceText.toLongOrNull() ?: 0L,
                    addonIngredientId,
                    addonCostText.toLongOrNull() ?: 0L
                )
            },
            enabled = name.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Simpan Produk")
        }

        if (onDelete != null) {
            TextButton(
                onClick = onDelete,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(contentColor = extra.danger)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Hapus Produk")
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
    }
}
