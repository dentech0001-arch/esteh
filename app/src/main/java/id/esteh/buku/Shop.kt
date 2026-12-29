package id.esteh.buku

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import java.time.LocalDate

@Composable
fun Catalog(book: Book, edit: (Product?) -> Unit, restock: (Product) -> Unit) {
    val active = book.products.filter { it.active }
    var search by rememberSaveable { mutableStateOf("") }
    Page {
        item { Heading("Produk", "${active.size} aktif · ${active.sumOf { it.stock.toLong() }} gelas tersedia") }
        item { Primary("Tambah produk", Icons.Outlined.Add) { edit(null) } }
        if (book.products.isEmpty()) item {
            Tile { Label("Mulai dari menu jualanmu"); Hint("Isi nama, harga jual, modal, dan stok dalam gelas.") }
        }
        if (book.products.size > 4) item { SearchBox(search) { search = it } }
        items(book.products.filter { it.name.contains(search, true) }, key = { it.id }) { p ->
            Tile {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Badge(Icons.Outlined.LocalCafe, p.active && p.stock <= 5)
                    Column(Modifier.weight(1f)) {
                        Label(p.name)
                        Hint("Jual " + money(p.price) + " · Modal " + money(p.cost))
                    }
                    IconButton({ edit(p) }) { Icon(Icons.Outlined.Edit, "Ubah ${p.name}") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (p.active) "Stok ${p.stock} gelas" else "Nonaktif · ${p.stock} gelas",
                        Modifier.weight(1f), fontWeight = FontWeight.Bold,
                        color = if (p.stock <= 5 && p.active) colors.error else colors.primary)
                    TextButton({ restock(p) }) { Text("+ Tambah stok") }
                }
            }
        }
    }
}

@Composable
fun SearchBox(value: String, input: (String) -> Unit) {
    OutlinedTextField(value, input, singleLine = true, modifier = Modifier.fillMaxWidth(),
        leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text("Cari produk") })
}

@Composable
fun Checkout(vm: ShopModel, today: LocalDate, products: () -> Unit) {
    var recap by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable(today) { mutableStateOf(today.toString()) }
    val day = if (recap) LocalDate.parse(selected) else today
    val menu = vm.book.products.filter { it.active }
    var search by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    val sold = remember(vm.book, day) {
        vm.book.daily(day).filter { it.type == SALE }.groupBy { it.productId }
            .mapValues { (_, rows) -> rows.sumOf { it.qty.toLong() } }
    }
    var cart by rememberSaveable(recap, day) { mutableStateOf(hashMapOf<Long, Int>()) }
    val picked = menu.filter { cart.getOrDefault(it.id, 0) > 0 }
    val amount = picked.sumOf { it.price * cart.getValue(it.id) }
    val count = picked.sumOf { cart.getValue(it.id).toLong() }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            Page {
                item {
                    Heading("Penjualan", "Stok berkurang saat disimpan.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!recap, { recap = false }, { Text("Kasir") })
                        FilterChip(recap, { recap = true }, { Text("Rekap harian") })
                    }
                    if (recap) {
                        DateButton(day) { selected = it.toString() }
                        Hint("Isi hanya tambahan yang belum tercatat. Jumlah terjual sudah termasuk transaksi kasir.")
                    }
                }
                if (menu.isEmpty()) item {
                    Tile { Hint("Belum ada produk aktif."); Primary("Kelola produk", Icons.Outlined.Add, click = products) }
                }
                if (menu.size > 4) item { SearchBox(search) { search = it } }
                items(menu.filter { it.name.contains(search, true) }, key = { it.id }) { p ->
                    val qty = cart.getOrDefault(p.id, 0)
                    fun setQty(value: Int) {
                        cart = HashMap(cart).apply {
                            if (value > 0) put(p.id, value.coerceAtMost(p.stock)) else remove(p.id)
                        }
                    }
                    Tile {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Label(p.name)
                                Hint(money(p.price))
                            }
                            Text(if (p.stock == 0) "Habis" else "Stok ${p.stock}",
                                color = if (p.stock <= 5) colors.error else colors.primary, fontWeight = FontWeight.Bold)
                        }
                        if (recap) Hint("Tercatat ${sold[p.id] ?: 0} gelas · Tambahkan di bawah")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(money(qty * p.price), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            IconButton({ setQty(qty - 1) }, enabled = qty > 0) {
                                Icon(Icons.Outlined.Remove, "Kurangi ${p.name}")
                            }
                            OutlinedTextField(if (qty == 0) "" else qty.toString(), {
                                if (it.length <= 6 && it.all(Char::isDigit)) setQty(it.toIntOrNull() ?: 0)
                            }, modifier = Modifier.width(92.dp), singleLine = true, enabled = p.stock > 0,
                                textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center),
                                placeholder = { Text("0") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            FilledTonalIconButton({ setQty(qty + 1) }, enabled = qty < p.stock) {
                                Icon(Icons.Outlined.Add, "Tambah ${p.name}")
                            }
                        }
                    }
                }
            }
        }
        if (menu.isNotEmpty()) Surface(shadowElevation = 6.dp) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Primary("Simpan $count gelas · ${money(amount)}", Icons.Outlined.Check,
                    count > 0 && !vm.busy) { confirm = true }
            }
        }
    }
    if (confirm) {
        val detail = picked.joinToString("\n") { "${it.name} × ${cart[it.id]}" }
        Confirm("Simpan ${money(amount)}?", "${day.pretty()}\n\n$detail\n\nStok akan berkurang sesuai jumlah di atas.",
            "Simpan", { confirm = false }) {
            val quantities = cart.toMap()
            vm.runTask("Penjualan tersimpan", { cart = hashMapOf(); confirm = false; search = "" }) {
                sell(day, quantities, recap)
            }
        }
    }
}
