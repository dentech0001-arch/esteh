package id.esteh.buku

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*

@Composable
fun Home(book: Book, day: LocalDate, go: (Int) -> Unit, edit: (Entry) -> Unit, data: () -> Unit) {
    val today = remember(book, day) { Summary(book.daily(day)) }
    val low = book.products.filter { it.active && it.stock <= 5 }
    Page {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Image(painterResource(R.drawable.koen_tji_tea), null,
                    Modifier.size(width = 78.dp, height = 52.dp).clip(RoundedCornerShape(15.dp)),
                    contentScale = ContentScale.Crop)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.app_name), fontSize = 23.sp, lineHeight = 27.sp, fontWeight = FontWeight.Black,
                        letterSpacing = (-1).sp)
                    Hint(day.pretty("EEEE, d MMM yyyy"))
                }
                FilledTonalIconButton(data) { Icon(Icons.Outlined.FolderOpen, "Cadangan dan pemulihan") }
            }
        }
        item { TotalCard("Selisih kas hari ini", today) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Metric("${today.cups} gelas", "Terjual hari ini", 4, Modifier.weight(1f)) { go(1) }
                Metric("${low.size} varian", "Stok ≤ 5 gelas", 1, Modifier.weight(1f)) { go(2) }
            }
        }
        item {
            if (book.products.none { it.active }) {
                Primary("Tambah produk", Icons.Outlined.Add) { go(2) }
                if (book.products.isEmpty()) {
                    TextButton(data, Modifier.fillMaxWidth()) { Text("Pulihkan cadangan dari Esteh") }
                }
            } else Primary("Buka kasir", Icons.Outlined.ShoppingBag) { go(1) }
        }
        item { WeekGraph(book, day) }
        today.ranking.firstOrNull()?.let { best ->
            item {
                Tile {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Badge(Icons.Outlined.Star)
                        Column(Modifier.weight(1f)) { Hint("Terlaris hari ini"); Label(best.first) }
                        Pill("${best.second} gelas")
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Label("Transaksi hari ini")
                TextButton({ go(3) }) { Text("Lihat semua") }
            }
        }
        history(today.rows.take(6), edit)
    }
}

@Composable
private fun Metric(value: String, title: String, style: Int, modifier: Modifier, go: () -> Unit) {
    val f = flavors[style]
    Box(modifier.clip(RoundedCornerShape(21.dp)).background(f.light).clickable(onClick = go)) {
        Box(Modifier.align(Alignment.TopEnd).offset(18.dp, (-16).dp).size(66.dp)
            .background(f.drink.copy(alpha = .22f), CircleShape))
        Column(Modifier.padding(14.dp)) {
            Icon(if (style == 4) Icons.Outlined.LocalDrink else Icons.Outlined.Inventory2,
                null, Modifier.size(22.dp), tint = f.ink)
            Spacer(Modifier.height(8.dp))
            Text(value, color = f.ink, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
            Text(title, color = f.ink, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Icon(Icons.Outlined.NorthEast, null, Modifier.align(Alignment.TopEnd).padding(12.dp).size(18.dp),
            tint = f.ink)
    }
}

@Composable
fun WeekGraph(book: Book, day: LocalDate) {
    val week = remember(book, day) {
        (6 downTo 0).map { offset ->
            val date = day.minusDays(offset.toLong())
            date to book.daily(date).filter { it.type == SALE && !it.cancelled() }.sumOf { it.amount() }
        }
    }
    var highlighted by remember(day) { mutableStateOf(day) }
    val top = week.maxOf { it.second }.coerceAtLeast(1L)
    Tile {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Hint("Penjualan 7 hari")
                Label(money(week.sumOf { it.second }))
            }
            Pill(highlighted.pretty("d MMM") + " · " + money(week.first { it.first == highlighted }.second))
        }
        Row(Modifier.fillMaxWidth()) {
            week.forEach { (date, value) ->
                val chosen = date == highlighted
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { highlighted = date },
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(98.dp).width(22.dp).background(colors.surfaceVariant, CircleShape),
                        contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight(value.toFloat() / top)
                            .background(if (chosen) Color(0xFFF99E44) else colors.primary, CircleShape))
                    }
                    Text(date.pretty("EEE"), color = if (chosen) colors.primary else colors.onSurfaceVariant,
                        fontSize = 12.sp, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

private val statusFilters = listOf("Semua", "Aktif", "Dibatalkan")
private fun Summary.filtered(index: Int) = when (index) {
    1 -> valid
    2 -> rows.filter { it.cancelled() }
    else -> rows
}

@Composable
fun Cash(book: Book, today: LocalDate, add: (String, LocalDate) -> Unit, edit: (Entry) -> Unit, correct: (Entry) -> Unit) {
    var date by rememberSaveable(today) { mutableStateOf(today.toString()) }
    val day = LocalDate.parse(date)
    val summary = remember(book, day) { Summary(book.daily(day)) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val yesterday = today.minusDays(1)
    fun select(next: LocalDate) {
        date = next.toString()
        index = 0
    }
    Page {
        item {
            Heading("Kas harian", day.pretty("EEEE")) {
                DateButton(day) { select(it) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 5.dp).clip(RoundedCornerShape(17.dp))
                .background(colors.surface), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ select(day.minusDays(1)) }, enabled = day > LocalDate.of(1900, 1, 1)) {
                    Icon(Icons.Outlined.ChevronLeft, "Hari sebelumnya")
                }
                listOf("Kemarin" to yesterday, "Hari ini" to today).forEach { (name, target) ->
                    val chosen = day == target
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                        .background(if (chosen) colors.primaryContainer else Color.Transparent)
                        .clickable { select(target) }.heightIn(min = 40.dp), contentAlignment = Alignment.Center) {
                        Text(name, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            color = if (chosen) colors.onPrimaryContainer else colors.onSurfaceVariant)
                    }
                }
                IconButton({ select(day.plusDays(1)) }, enabled = day < today) {
                    Icon(Icons.Outlined.ChevronRight, "Hari berikutnya")
                }
            }
        }
        item { TotalCard("Selisih kas · " + day.pretty("d MMM"), summary) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf(SALE, INCOME, EXPENSE).forEach { type ->
                    val f = flavors[if (type == INCOME) 4 else 2]
                    Button({ add(type, day) }, modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                        colors = if (type == SALE) ButtonDefaults.buttonColors()
                            else ButtonDefaults.buttonColors(containerColor = f.light, contentColor = f.ink),
                        shape = RoundedCornerShape(15.dp), contentPadding = PaddingValues(3.dp)) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(15.dp))
                        Text(type, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Label("Riwayat kas")
            Hint("Ketuk pensil untuk mengedit atau pilih transaksi untuk melihat detail.")
        }
        item { Segments(statusFilters, index) { index = it } }
        history(summary.filtered(index), edit, correct)
    }
}

@Composable
fun Reports(book: Book, period: YearMonth, change: (YearMonth) -> Unit, edit: (Entry) -> Unit, export: () -> Unit) {
    val summary = remember(book, period) { Summary(book.month(period)) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var expand by remember(period) { mutableStateOf(false) }
    Page {
        item { Heading("Laporan", "Ringkasan per bulan") }
        item {
            Row(Modifier.fillMaxWidth().background(colors.surface, RoundedCornerShape(17.dp)),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton({ change(period.minusMonths(1)) }) { Icon(Icons.Outlined.ChevronLeft, "Bulan lalu") }
                Label(period.pretty())
                IconButton({ change(period.plusMonths(1)) }, enabled = period < YearMonth.now()) {
                    Icon(Icons.Outlined.ChevronRight, "Bulan berikutnya")
                }
            }
        }
        item { TotalCard("Selisih kas", summary) }
        item { Primary("Ekspor CSV · ${period.pretty()}", Icons.Outlined.FileDownload, true, export) }
        item {
            Tile {
                Hint("Margin kotor · ${summary.cups} gelas terjual")
                Label(money(summary.margin))
                Hint("Penjualan dikurangi modal per gelas. Pengeluaran kas dihitung terpisah.")
            }
        }
        if (summary.sales.isNotEmpty()) {
            item {
                Tile {
                    Label("Penjualan per kategori")
                    val total = summary.categorySales.sumOf { it.amount }
                    summary.categorySales.forEach { c ->
                        val f = flavors[book.categories.find { it.name == c.name }?.style ?: 3]
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Label(c.name); Hint("${c.cups} gelas") }
                            Text(money(c.amount), fontWeight = FontWeight.Bold)
                        }
                        Box(Modifier.height(7.dp).fillMaxWidth().background(colors.surfaceVariant, CircleShape)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(c.amount.toFloat() / total)
                                .background(f.base, CircleShape))
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Varian terjual", Modifier.weight(1f))
                    TextButton({ expand = !expand }) { Text(if (expand) "Ringkas" else "Lihat semua") }
                }
            }
            items(if (expand) summary.ranking else summary.ranking.take(3)) { (name, count) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.weight(1f))
                    Pill("$count gelas")
                }
            }
        }
        item { Label("Riwayat bulan ini"); Hint("Pembatalan tidak menambah total. CSV memuat semua status.") }
        item { Segments(statusFilters, index) { index = it } }
        history(summary.filtered(index), edit)
    }
}
