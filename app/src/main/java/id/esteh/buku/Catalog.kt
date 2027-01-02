package id.esteh.buku

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable
fun SearchBox(value: String, input: (String) -> Unit) {
    OutlinedTextField(value, input, singleLine = true, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = colors.surface,
            focusedContainerColor = colors.surface, unfocusedBorderColor = colors.outline.copy(alpha = .18f)),
        leadingIcon = { Icon(Icons.Outlined.Search, null, tint = colors.primary) },
        trailingIcon = { if (value.isNotEmpty()) IconButton({ input("") }) { Icon(Icons.Outlined.Close, "Hapus pencarian") } },
        placeholder = { Text("Cari nama varian") })
}

@Composable
fun CategoryBar(groups: List<DrinkCategory>, value: Long, all: Boolean = true, select: (Long) -> Unit) {
    val options = if (all) listOf(DrinkCategory(0, "Semua", 0)) + groups else groups
    val state = rememberLazyListState()
    LaunchedEffect(value) {
        val i = options.indexOfFirst { it.id == value }
        if (i >= 0 && state.layoutInfo.visibleItemsInfo.none { it.index == i && it.offset >= 0 &&
                it.offset + it.size <= state.layoutInfo.viewportEndOffset }) state.scrollToItem(i)
    }
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        items(options, key = { it.id }) { item ->
            val chosen = item.id == value
            val f = flavors[item.style]
            Row(Modifier.clip(CircleShape).background(if (chosen) Green else colors.surface)
                .border(1.dp, if (chosen) Green else colors.outline.copy(alpha = .21f), CircleShape)
                .clickable { select(item.id) }.heightIn(min = 44.dp).padding(horizontal = 7.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (item.id != 0L) Box(Modifier.size(9.dp).background(f.drink, CircleShape))
                Text(item.name, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    color = if (chosen) Color.White else colors.onSurface)
                if (!all && chosen) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = Lime)
            }
        }
    }
}

@Composable
fun CategoryPicker(groups: List<DrinkCategory>, current: Long, pick: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        val group = groups.first { it.id == current }
        OutlinedButton({ expanded = true }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(10.dp)) {
            Cup(group.style, 36.dp)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Hint("Kategori")
                Text(group.name, fontWeight = FontWeight.Bold)
            }
            Icon(Icons.Outlined.ExpandMore, "Pilih kategori")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            groups.forEach { c ->
                DropdownMenuItem(text = { Text(c.name) }, leadingIcon = { Cup(c.style, 32.dp) },
                    onClick = { pick(c.id); expanded = false })
            }
        }
    }
}

@Composable
fun Catalog(vm: ShopModel, restock: (Product) -> Unit) {
    val book = vm.book
    val active = book.products.filter { it.active }
    var search by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableLongStateOf(0) }
    var manage by remember { mutableStateOf(false) }
    var product by remember { mutableStateOf<Product?>(null) }
    var form by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf(setOf<Long>()) }
    var move by remember { mutableStateOf(false) }
    val archiveCount = book.products.count { it.archived }
    var archive by rememberSaveable { mutableStateOf(false) }
    val inArchive = archive && archiveCount > 0
    val visible = book.products.filter {
        it.archived == inArchive && (category == 0L || it.categoryId == category) &&
            it.name.contains(search.trim(), true)
    }
    val stop = { chosen = emptySet<Long>(); selecting = false; move = false }
    fun toggle(id: Long) { chosen = if (id in chosen) chosen - id else chosen + id }
    val grid = rememberLazyGridState()
    LaunchedEffect(search, category, inArchive) { grid.scrollToItem(0) }
    if (form) {
        ProductForm(vm, product, category.takeIf { it > 0 } ?: book.categories.first().id) { saved ->
            if (saved != null) {
                archive = false
                if (category != 0L) category = saved.categoryId
                search = ""
            }
            form = false
        }
        return
    }
    val tiled = vm.grid && !selecting
    Column {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Heading(if (inArchive) "Arsip" else "Produk",
                if (inArchive) "$archiveCount produk tersimpan" else "${active.size} aktif · ${active.sumOf { it.stock.toLong() }} gelas") {
                FilledTonalButton({ manage = true }, enabled = !selecting) {
                    Icon(Icons.Outlined.Category, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Kategori")
                }
            }
            if (book.products.isNotEmpty()) SearchBox(search) { search = it }
            CategoryBar(book.categories, category) { category = it }
            if (book.products.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selecting) {
                        TextButton({
                            val ids = visible.map { it.id }
                            chosen = if (ids.all { it in chosen }) chosen - ids.toSet() else chosen + ids
                        }) { Text(if (visible.isNotEmpty() && visible.all { it.id in chosen }) "Lepas semua" else "Pilih semua") }
                        Spacer(Modifier.weight(1f))
                        TextButton(stop) { Text("Selesai") }
                    } else {
                        if (archiveCount > 0) TextButton({
                            archive = !inArchive
                            category = 0L
                            search = ""
                        }) {
                            Icon(if (inArchive) Icons.Outlined.ChevronLeft else Icons.Outlined.Archive,
                                null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (inArchive) "Kembali" else "Arsip ($archiveCount)")
                        } else Hint("${visible.size} varian")
                        Spacer(Modifier.weight(1f))
                        if (!inArchive) TextButton({ selecting = true }) {
                            Icon(Icons.Outlined.Checklist, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Pindah kategori")
                        }
                        IconButton(vm::toggleGrid) {
                            if (tiled) Icon(Icons.AutoMirrored.Outlined.ViewList, "Tampilan daftar", tint = colors.primary)
                            else Icon(Icons.Outlined.GridView, "Tampilan kisi", tint = colors.primary)
                        }
                    }
                }
            }
        }
        LazyVerticalGrid(if (tiled) GridCells.Adaptive(145.dp) else GridCells.Fixed(1),
            state = grid, modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (inArchive) item(span = { GridItemSpan(maxLineSpan) }) {
                Hint("Ketuk produk untuk memulihkannya. Riwayat penjualan tetap tersimpan.")
            }
            if (visible.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Tile {
                    Label(if (search.isEmpty()) "Belum ada varian" else "Varian tidak ditemukan")
                    Hint(if (search.isEmpty()) "Tambah produk atau pilih kategori lain." else "Coba kata lain atau pilih Semua.")
                }
            }
            items(visible, key = { it.id }) { p ->
                val group = book.category(p.categoryId)
                val f = flavors[group.style]
                val onClick = { if (selecting) toggle(p.id) else { product = p; form = true } }
                val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp))
                    .background(if (p.id in chosen) colors.primaryContainer else colors.surface)
                    .clickable(onClick = onClick)
                val info: @Composable () -> Unit = {
                    Pill(group.name, f.light, f.ink)
                    Label(p.name)
                    Text(money(p.price), fontSize = 15.sp, color = colors.primary, fontWeight = FontWeight.Bold)
                    Text(if (p.active || p.archived) "Stok ${p.stock} gelas" else "Nonaktif · ${p.stock} gelas",
                        fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium,
                        color = if (p.stock <= 5 && p.active) colors.error else colors.onSurfaceVariant)
                }
                val actions: @Composable () -> Unit = {
                    if (p.archived) {
                        TextButton(onClick) { Text("Pulihkan") }
                    } else if (selecting) Checkbox(p.id in chosen, { toggle(p.id) })
                    else {
                        IconButton(onClick) { Icon(Icons.Outlined.Edit, "Ubah ${p.name}", tint = colors.onSurfaceVariant) }
                        TextButton({ restock(p) }) { Text("+ Stok") }
                    }
                }
                if (tiled) {
                    Column(card.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ProductPicture(p.photo, group.style, Modifier.fillMaxWidth().height(94.dp)
                            .clip(RoundedCornerShape(15.dp)).background(f.light))
                        info()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { actions() }
                    }
                } else {
                    Row(card.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 5.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (p.photo.isEmpty()) Cup(group.style, 57.dp)
                        else ProductPicture(p.photo, group.style, Modifier.size(57.dp).clip(RoundedCornerShape(15.dp)))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { info() }
                        Column(horizontalAlignment = Alignment.End) { actions() }
                    }
                }
            }
        }
        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (selecting) Primary("Pindahkan ${chosen.size} produk", Icons.AutoMirrored.Outlined.DriveFileMove,
                chosen.isNotEmpty()) { move = true }
            else if (inArchive) Primary("Kembali ke produk", Icons.Outlined.Inventory2) {
                archive = false
                search = ""
                category = 0L
            }
            else Primary("Tambah produk", Icons.Outlined.Add) { product = null; form = true }
        }
    }
    if (manage) ManageCategories(vm) {
        if (book.categories.none { it.id == category }) category = 0
        manage = false
    }
    if (move) {
        var target by remember { mutableLongStateOf(book.categories.first().id) }
        AlertDialog(onDismissRequest = { move = false }, title = { Text("Pindahkan ${chosen.size} produk") },
            text = { CategoryPicker(book.categories, target) { target = it } },
            confirmButton = { Button({
                val ids = chosen
                val destination = target
                vm.runTask("Kategori diperbarui", { category = destination; search = ""; stop() }) {
                    moveProducts(ids, destination)
                }
            }, enabled = !vm.busy) { Text("Pindahkan") } },
            dismissButton = { TextButton({ move = false }) { Text("Batal") } })
    }
}

@Composable
fun ManageCategories(vm: ShopModel, close: () -> Unit) {
    val book = vm.book
    var editing by remember { mutableStateOf<DrinkCategory?>(null) }
    var deleting by remember { mutableStateOf<DrinkCategory?>(null) }
    val current = editing
    val remove = deleting
    if (remove != null) {
        Confirm("Hapus ${remove.name}?", "Riwayat penjualan tetap tersimpan.", "Hapus", { deleting = null }) {
            vm.runTask("Kategori dihapus", { deleting = null; editing = null }) { removeCategory(remove.id) }
        }
    } else if (current == null) {
        AlertDialog(onDismissRequest = close, title = { Text("Kategori produk") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                book.categories.forEach { c ->
                    Row(Modifier.fillMaxWidth().clickable { editing = c }.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Cup(c.style, 44.dp)
                        Column(Modifier.weight(1f)) {
                            Label(c.name)
                            Hint("${book.products.count { !it.archived && it.categoryId == c.id }} varian")
                        }
                        Icon(Icons.Outlined.Edit, "Ubah kategori ${c.name}", tint = colors.primary)
                    }
                }
            }
        }, confirmButton = { Button({ editing = DrinkCategory(name = "", style = 4) }) { Text("+ Kategori") } },
            dismissButton = { TextButton(close) { Text("Tutup") } })
    } else {
        var name by remember(current) { mutableStateOf(current.name) }
        var style by remember(current) { mutableIntStateOf(current.style) }
        AlertDialog(onDismissRequest = { editing = null }, title = {
            Text(if (current.id == 0L) "Kategori baru" else "Ubah kategori")
        }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it.take(32) }, label = { Text("Nama kategori") },
                    singleLine = true, enabled = current.id != OTHER)
                Hint("Pilih gambar minuman")
                flavors.indices.chunked(3).forEach { trio ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        trio.forEach { i ->
                            Box(Modifier.clip(RoundedCornerShape(20.dp))
                                .border(2.dp, if (style == i) colors.primary else Color.Transparent, RoundedCornerShape(20.dp))
                                .clickable { style = i }.padding(5.dp)) {
                                Cup(i, 54.dp)
                                if (style == i) Icon(Icons.Outlined.CheckCircle, "Dipilih",
                                    Modifier.size(18.dp).background(Color.White, CircleShape), tint = Green)
                            }
                        }
                    }
                }
                if (current.id == OTHER) Hint("Nama Lainnya dipakai untuk produk dari versi lama.")
                else if (current.id > 0 && book.products.none { !it.archived && it.categoryId == current.id }) {
                    TextButton({ deleting = current }) { Text("Hapus kategori", color = colors.error) }
                } else if (current.id > 0) Hint("Pindahkan semua varian untuk menghapus kategori ini.")
            }
        }, confirmButton = { Button({
            val updated = current.copy(name = name.trim(), style = style)
            vm.runTask("Kategori disimpan", { editing = null }) { saveCategory(updated) }
        }, enabled = name.isNotBlank() && !vm.busy) { Text("Simpan") } },
            dismissButton = { TextButton({ editing = null }) { Text("Batal") } })
    }
}
