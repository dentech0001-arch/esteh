package id.esteh.buku

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
private fun Form(title: String, close: () -> Unit, enabled: Boolean, save: () -> Unit,
                 content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = close)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(close) { Icon(Icons.Outlined.ChevronLeft, "Kembali") }
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Tile(content = content)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(close, Modifier.weight(1f).heightIn(min = 52.dp)) { Text("Batal") }
            Button(save, Modifier.weight(1.4f).heightIn(min = 52.dp), enabled = enabled) { Text("Simpan") }
        }
    }
}

@Composable
private fun NumberBox(label: String, value: String, max: Int = 9, update: (String) -> Unit) {
    OutlinedTextField(value, { if (it.length <= max && it.all(Char::isDigit)) update(it) },
        Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}

@Composable
fun ProductForm(vm: ShopModel, old: Product?, initial: Long, finish: (Product?) -> Unit) {
    var category by remember { mutableLongStateOf(old?.categoryId ?: initial) }
    var name by remember { mutableStateOf(old?.name.orEmpty()) }
    var price by remember { mutableStateOf(old?.price?.toString().orEmpty()) }
    var cost by remember { mutableStateOf(old?.cost?.toString().orEmpty()) }
    var stock by remember { mutableStateOf(old?.stock?.toString().orEmpty()) }
    var active by remember { mutableStateOf(old == null || old.active || old.archived) }
    var photo by remember { mutableStateOf(old?.photo.orEmpty()) }
    var loading by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val used = old != null && vm.book.entries.any { it.productId == old.id }
    val title = when {
        old == null -> "Tambah produk"
        old.archived -> "Pulihkan produk"
        else -> "Ubah produk"
    }
    if (deleting && old != null) {
        Confirm("Hapus ${old.name}?", if (used)
            "Produk disimpan di Arsip dan hilang dari kasir. Riwayat penjualan dan stok tetap tersimpan. Produk bisa dipulihkan."
            else "Produk ini belum memiliki transaksi. Produk, foto, dan stoknya akan dihapus permanen.",
            if (used) "Arsipkan" else "Hapus", { deleting = false }) {
            vm.runTask(if (used) "Produk diarsipkan" else "Produk dihapus", { finish(null) }) { removeProduct(old.id) }
        }
    }
    Form(title, { finish(null) },
        !vm.busy && !loading && !deleting && name.isNotBlank() && (price.toLongOrNull() ?: 0) > 0 && stock.isNotEmpty(), {
            val item = Product(old?.id ?: 0, name.trim(), price.toLong(), cost.toLongOrNull() ?: 0,
                stock.toInt(), active, category, photo)
            vm.runTask("Produk disimpan", { finish(item) }) { save(item) }
        }) {
        PhotoPicker(photo, vm.book.category(category).style, loading, { loading = it }) { photo = it }
        CategoryPicker(vm.book.categories, category) { category = it }
        OutlinedTextField(name, { name = it.take(60) }, modifier = Modifier.fillMaxWidth(), label = { Text("Nama varian") }, singleLine = true)
        NumberBox("Harga jual (Rp)", price) { price = it }
        NumberBox("Modal per gelas (Rp)", cost) { cost = it }
        NumberBox("Stok tersedia (gelas)", stock, 6) { stock = it }
        Hint("Modal kosong dihitung Rp0. Stok di sini mengganti jumlah yang tersedia.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tampil di kasir", Modifier.weight(1f))
            Switch(active, { active = it })
        }
        if (old != null && (!old.archived || !used)) {
            TextButton({ deleting = true }, enabled = !vm.busy && !loading) { Text("Hapus produk", color = colors.error) }
        }
    }
}

@Composable
fun StockForm(vm: ShopModel, p: Product, close: () -> Unit) {
    var added by remember { mutableStateOf("") }
    val qty = added.toIntOrNull() ?: 0
    Form("Tambah stok", close, !vm.busy && qty > 0 && p.stock + qty <= MAX_STOCK, {
        vm.runTask("Stok ditambah", close) {
            val current = requireNotNull(product(p.id))
            save(current.copy(stock = current.stock + qty))
        }
    }) {
        Label(p.name)
        NumberBox("Tambahan (gelas)", added, 6) { added = it }
        Hint("${p.stock} → ${p.stock + qty} gelas. Catat biaya belanja terpisah di menu Kas.")
    }
}

@Composable
fun EntryForm(vm: ShopModel, old: Entry?, type: String, defaultDay: LocalDate, close: () -> Unit,
              delete: () -> Unit) {
    val originalDay = old?.day?.let(LocalDate::parse) ?: defaultDay
    if (type == SALE) {
        SaleForm(vm, old, originalDay, close, delete)
        return
    }
    var date by remember { mutableStateOf(originalDay) }
    var label by remember { mutableStateOf(old?.label.orEmpty()) }
    var note by remember { mutableStateOf(old?.note.orEmpty()) }
    var kind by remember { mutableStateOf(type) }
    var value by remember { mutableStateOf(old?.price?.toString().orEmpty()) }
    val num = value.toLongOrNull() ?: 0L
    Form(if (old == null) type else "Ubah catatan kas", close,
        !vm.busy && label.isNotBlank() && num > 0, {
            val updated = Entry(old?.id ?: 0, date.toString(), kind, label.trim(), num, note = note.trim())
            vm.runTask("Catatan disimpan · ${date.pretty()}", close) { record(updated) }
        }) {
        DateButton(date) { date = it }
        if (old != null) Segments(listOf(INCOME, EXPENSE), if (kind == INCOME) 0 else 1) {
            kind = if (it == 0) INCOME else EXPENSE
        }
        OutlinedTextField(label, { label = it.take(80) }, modifier = Modifier.fillMaxWidth(), label = { Text("Kategori") },
            placeholder = { Text(if (kind == EXPENSE) "Misal, beli gula" else "Misal, bonus") },
            singleLine = true)
        NumberBox("Nominal (Rp)", value) { value = it }
        OutlinedTextField(note, { note = it.take(250) }, modifier = Modifier.fillMaxWidth(), label = { Text("Catatan opsional") })
        if (old != null) TextButton(delete) { Text("Hapus catatan", color = colors.error) }
    }
}

@Composable
private fun SaleForm(vm: ShopModel, old: Entry?, originalDay: LocalDate, close: () -> Unit, delete: () -> Unit) {
    val book = vm.book
    val choices = book.products.filter { it.active || it.id == old?.productId }
    var selected by remember { mutableLongStateOf(old?.productId ?: 0L) }
    val item = choices.firstOrNull { it.id == selected }
    val original = old?.takeIf { it.productId == selected }
    var expanded by remember { mutableStateOf(false) }
    var date by remember { mutableStateOf(originalDay) }
    var qty by remember { mutableStateOf((old?.qty ?: 1).toString()) }
    var price by remember(selected) { mutableStateOf((original?.price ?: item?.price)?.toString().orEmpty()) }
    var cost by remember(selected) { mutableStateOf((original?.cost ?: item?.cost)?.toString().orEmpty()) }
    var note by remember { mutableStateOf(old?.note ?: "Rekap") }
    val count = qty.toIntOrNull() ?: 0
    val unit = price.toLongOrNull() ?: 0L
    val after = (item?.stock ?: 0) + (original?.qty ?: 0) - count
    val previous = old?.takeIf { it.productId != selected }?.let { sale ->
        book.products.first { it.id == sale.productId }
    }
    val canReturn = previous == null || previous.stock + (old?.qty ?: 0) <= MAX_STOCK
    fun display(product: Product): String {
        val source = old?.takeIf { it.productId == product.id }
        val category = source?.category ?: book.category(product.categoryId).name
        return "${source?.label ?: product.name} · $category"
    }
    Form(if (old == null) "Tambah penjualan" else "Ubah penjualan", close,
        !vm.busy && item != null && count > 0 && unit > 0 && after in 0..MAX_STOCK && canReturn, {
            val p = requireNotNull(item)
            val updated = Entry(old?.id ?: 0L, date.toString(), SALE, p.name, unit, count,
                p.id, cost.toLongOrNull() ?: 0L, note.trim())
            vm.runTask("Penjualan disimpan · ${date.pretty()}", close) { record(updated) }
        }) {
        DateButton(date) { date = it }
        if (choices.isEmpty()) Hint("Tambahkan produk aktif di menu Produk terlebih dahulu.")
        else Box {
            OutlinedButton({ expanded = true }, Modifier.fillMaxWidth()) {
                Text(item?.let { display(it) } ?: "Pilih produk")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                choices.forEach { choice ->
                    DropdownMenuItem(text = { Text(display(choice)) },
                        onClick = { selected = choice.id; expanded = false })
                }
            }
        }
        if (item != null) {
            NumberBox("Jumlah gelas", qty, 6) { qty = it }
            NumberBox("Harga per gelas (Rp)", price) { price = it }
            NumberBox("Modal per gelas (Rp)", cost) { cost = it }
            Label("Total ${money(count * unit)}")
            if (previous != null) Hint("Stok ${previous.name} kembali ${old?.qty} gelas.")
            when {
                after < 0 -> Text("Stok kurang ${-after} gelas.", color = colors.error)
                after > MAX_STOCK || !canReturn -> Text("Stok melebihi 999.999 gelas.", color = colors.error)
                else -> Hint("Stok ${item.name} sekarang ${item.stock} → $after gelas.")
            }
            Hint("Harga dan modal hanya berlaku untuk transaksi ini.")
            OutlinedTextField(note, { note = it.take(250) }, modifier = Modifier.fillMaxWidth(), label = { Text("Catatan opsional") })
        }
        if (old != null) TextButton(delete) { Text("Hapus catatan", color = colors.error) }
    }
}
