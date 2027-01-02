package id.esteh.buku

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.LocalDate

@Composable
fun Checkout(vm: ShopModel, today: LocalDate, products: () -> Unit) {
    var recap by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable(today) { mutableStateOf(today.toString()) }
    val day = if (recap) LocalDate.parse(selected) else today
    val book = vm.book
    val menu = book.products.filter { it.active }
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableLongStateOf(0L) }
    var confirm by remember { mutableStateOf(false) }
    var clear by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf<Product?>(null) }
    val sold = remember(book, day) {
        book.daily(day).filter { it.type == SALE && !it.cancelled() }.groupBy { it.productId }
            .mapValues { (_, rows) -> rows.sumOf { it.qty.toLong() } }
    }
    val actual = filter.takeIf { group -> book.categories.any { it.id == group } } ?: 0L
    val shown = menu.filter { (actual == 0L || it.categoryId == actual) && it.name.contains(search.trim(), true) }
    val focus = LocalFocusManager.current
    // Keep both unsaved carts separate when changing mode or visiting a different tab.
    var regular by rememberSaveable { mutableStateOf(hashMapOf<Long, Int>()) }
    var daily by rememberSaveable { mutableStateOf(hashMapOf<Long, Int>()) }
    val cart = if (recap) daily else regular
    fun setCart(next: HashMap<Long, Int>) { if (recap) daily = next else regular = next }
    fun setQty(p: Product, value: Int) {
        focus.clearFocus()
        setCart(HashMap(cart).apply {
            if (value > 0) put(p.id, value.coerceAtMost(p.stock)) else remove(p.id)
        })
    }
    val picked = menu.filter { it.id in cart }
    val amount = picked.sumOf { it.price * cart.getValue(it.id) }
    val count = picked.sumOf { cart.getValue(it.id).toLong() }
    val valid = cart.size == picked.size && picked.all { cart.getValue(it.id) in 1..it.stock }
    val grid = rememberLazyGridState()
    LaunchedEffect(search, actual, recap) { grid.scrollToItem(0) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Segments(listOf("Kasir", "Rekap harian"), if (recap) 1 else 0) { recap = it == 1 }
            SearchBox(search) { search = it }
            CategoryBar(book.categories, actual) { filter = it; focus.clearFocus() }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed((LocalConfiguration.current.screenWidthDp / 178).coerceIn(2, 5)),
            state = grid, modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (recap) item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    DateButton(day) { selected = it.toString() }
                    Hint("Isi tambahan yang belum masuk kasir. Cek jumlah tercatat di setiap kartu.")
                }
            }
            if (shown.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Tile {
                    Label(if (menu.isEmpty()) "Mulai dari produk" else "Varian tidak ditemukan")
                    Hint(if (menu.isEmpty()) "Buat varian minuman dan isi stoknya di Produk." else "Pilih kategori lain atau ubah kata pencarian.")
                    if (search.isBlank()) Primary("Kelola produk", Icons.Outlined.Inventory2, click = products)
                }
            }
            items(shown, key = { it.id }) { p ->
                val qty = cart[p.id] ?: 0
                SaleCard(p, book.category(p.categoryId), qty, if (recap) sold[p.id] ?: 0L else null,
                    { input = p }, { setQty(p, it) })
            }
        }
        if (cart.isNotEmpty()) {
            Surface(color = colors.surface, shadowElevation = 8.dp) {
                Column(Modifier.padding(start = 12.dp, end = 16.dp, top = 7.dp, bottom = 9.dp)) {
                    if (!valid) Text("Produk atau stok berubah. Kurangi jumlah atau kosongkan pesanan.",
                        fontSize = 13.sp, color = colors.error)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton({ clear = true }) {
                            Icon(Icons.Outlined.DeleteOutline, "Batalkan pesanan", tint = colors.error)
                        }
                        Button({ focus.clearFocus(); confirm = true }, enabled = count > 0 && valid && !vm.busy,
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp), shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) {
                            Text("Cek · $count gelas", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            Text(money(amount), Modifier.widthIn(max = 143.dp), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            Icon(Icons.Outlined.ChevronRight, null, Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
    input?.let { p ->
        var qty by remember(p.id) { mutableStateOf(cart[p.id]?.toString().orEmpty()) }
        AlertDialog(onDismissRequest = { input = null }, title = { Text(p.name) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Hint("${book.category(p.categoryId).name} · Tersedia ${p.stock} gelas")
                OutlinedTextField(qty, { if (it.length <= 6 && it.all(Char::isDigit)) qty = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                    label = { Text("Jumlah gelas") }, isError = (qty.toIntOrNull() ?: 0) > p.stock)
            }
        }, confirmButton = {
            Button({ setQty(p, qty.toInt()); input = null }, enabled = (qty.toIntOrNull() ?: -1) in 0..p.stock) { Text("Terapkan") }
        }, dismissButton = { TextButton({ input = null }) { Text("Batal") } })
    }
    if (clear) Confirm("Batalkan pesanan?", "Keranjang ini akan dikosongkan. Stok dan kas belum berubah.",
        "Kosongkan", { clear = false }) { setCart(hashMapOf()); clear = false }
    if (confirm) {
        val detail = picked.joinToString("\n\n") {
            "${book.category(it.categoryId).name} · ${it.name}\n${cart[it.id]} × ${money(it.price)}  =  ${money(cart.getValue(it.id) * it.price)}"
        }
        Confirm("Simpan ${money(amount)}?", "${day.pretty()} · $count gelas\n\n$detail",
            "Simpan", { confirm = false }) {
            val quantities = cart.toMap()
            val isRecap = recap
            vm.runTask("Penjualan tersimpan", {
                if (isRecap) daily = hashMapOf() else regular = hashMapOf()
                confirm = false; search = ""
            }) { sell(day, quantities, isRecap) }
        }
    }
}

@Composable
fun SaleCard(p: Product, group: DrinkCategory, qty: Int, sold: Long?, enter: () -> Unit, change: (Int) -> Unit) {
    val f = flavors[group.style]
    val shape = RoundedCornerShape(21.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(colors.surface)
        .border(if (qty > 0) 2.dp else 1.dp, if (qty > 0) colors.primary else colors.outline.copy(alpha = .11f), shape)
        .clickable(enabled = p.stock > 0, onClick = enter).padding(9.dp)) {
        Box(Modifier.fillMaxWidth().height(82.dp).clip(RoundedCornerShape(15.dp))
            .background(Brush.linearGradient(listOf(f.light, f.drink.copy(alpha = .65f))))) {
            if (p.photo.isNotEmpty()) {
                ProductPicture(p.photo, group.style, Modifier.fillMaxSize())
                Box(Modifier.padding(6.dp)) { Pill(group.name, f.light, f.ink) }
            } else {
                Box(Modifier.align(Alignment.CenterEnd).offset(18.dp, 12.dp).size(94.dp)
                    .background(Color.White.copy(alpha = .32f), CircleShape))
                DrinkArt(group.style, Modifier.align(Alignment.CenterEnd).padding(end = 3.dp).size(76.dp))
                Column(Modifier.align(Alignment.TopStart).padding(7.dp).fillMaxWidth(.56f)) {
                    Text(group.name, color = f.ink, fontSize = 12.sp, lineHeight = 15.sp,
                        fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Column(Modifier.padding(start = 3.dp, end = 3.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(p.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 19.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(money(p.price), color = colors.primary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(if (p.stock == 0) "Stok habis" else "Stok ${p.stock}",
                color = if (p.stock <= 5) colors.error else colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
            if (sold != null) Hint("Tercatat $sold")
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(top = 5.dp)) {
            FilledTonalIconButton({ change(qty - 1) }, enabled = qty > 0, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Remove, "Kurangi ${p.name}")
            }
            Text(qty.toString(), Modifier.weight(1f), textAlign = TextAlign.Center,
                fontSize = if (qty < 1000) 16.sp else 11.sp, fontWeight = FontWeight.Bold)
            FilledIconButton({ change(qty + 1) }, enabled = qty < p.stock, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Add, "Tambah ${p.name}")
            }
        }
    }
}
