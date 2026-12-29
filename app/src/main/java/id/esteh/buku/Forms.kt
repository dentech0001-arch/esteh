package id.esteh.buku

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
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }, confirmButton = { Button(save, enabled = enabled) { Text("Simpan") } },
        dismissButton = { TextButton(close) { Text("Batal") } })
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
    var active by remember { mutableStateOf(old?.active ?: true) }
    Form(if (old == null) "Tambah produk" else "Ubah produk", { finish(null) },
        !vm.busy && name.isNotBlank() && (price.toLongOrNull() ?: 0) > 0 && stock.isNotEmpty(), {
            val item = Product(old?.id ?: 0, name.trim(), price.toLong(), cost.toLongOrNull() ?: 0,
                stock.toInt(), active, category)
            vm.runTask("Produk disimpan", { finish(item) }) { save(item) }
        }) {
        CategoryPicker(vm.book.categories, category) { category = it }
        OutlinedTextField(name, { name = it.take(60) }, label = { Text("Nama varian") }, singleLine = true)
        NumberBox("Harga jual (Rp)", price) { price = it }
        NumberBox("Modal per gelas (Rp)", cost) { cost = it }
        NumberBox("Stok tersedia (gelas)", stock, 6) { stock = it }
        Hint("Modal kosong dihitung Rp0. Stok di sini mengganti jumlah yang tersedia.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tampil di kasir", Modifier.weight(1f))
            Switch(active, { active = it })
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
    var date by remember { mutableStateOf(old?.day?.let { LocalDate.parse(it) } ?: defaultDay) }
    var label by remember { mutableStateOf(old?.label.orEmpty()) }
    var note by remember { mutableStateOf(old?.note.orEmpty()) }
    val sale = type == SALE
    var value by remember { mutableStateOf(if (sale) old!!.qty.toString() else old?.price?.toString().orEmpty()) }
    val num = value.toLongOrNull() ?: 0
    Form(if (old == null) type else "Ubah ${type.lowercase()}", close,
        !vm.busy && label.isNotBlank() && num > 0, {
            val updated = if (sale) old!!.copy(day = date.toString(), qty = num.toInt())
                else Entry(old?.id ?: 0, date.toString(), type, label.trim(), num, note = note.trim())
            vm.runTask("Catatan disimpan", close) { record(updated) }
        }) {
        DateButton(date) { date = it }
        if (sale) {
            Label(label)
            Hint(old!!.category)
            Hint("${money(old!!.price)} per gelas. Stok akan disesuaikan otomatis.")
            NumberBox("Jumlah gelas", value, 6) { value = it }
            Label(money(old!!.price * num))
        } else {
            OutlinedTextField(label, { label = it.take(80) }, label = { Text("Kategori") },
                placeholder = { Text(if (type == EXPENSE) "Misal, beli gula" else "Misal, bonus") },
                singleLine = true)
            NumberBox("Nominal (Rp)", value) { value = it }
            OutlinedTextField(note, { note = it.take(250) }, label = { Text("Catatan opsional") })
        }
        if (old != null) TextButton(delete) { Text("Hapus catatan", color = colors.error) }
    }
}
