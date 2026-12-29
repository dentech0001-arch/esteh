package id.esteh.buku

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*

@Composable
fun Home(book: Book, day: LocalDate, go: (Int) -> Unit, edit: (Entry) -> Unit, data: () -> Unit) {
    val today = remember(book, day) { Summary(book.daily(day)) }
    val low = book.products.filter { it.active && it.stock <= 5 }
    Page {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.esteh), null, Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)))
                Column(Modifier.weight(1f)) {
                    Text("Esteh", fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
                    Hint(day.pretty("EEEE, d MMM yyyy"))
                }
                IconButton(data) { Icon(Icons.Outlined.FolderOpen, "Cadangan dan pemulihan") }
            }
        }
        item { TotalCard("Selisih kas hari ini", today) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile(Modifier.weight(1f).clickable { go(1) }) {
                    Badge(Icons.Outlined.LocalCafe)
                    Label("${today.cups} gelas")
                    Hint("Terjual hari ini")
                }
                Tile(Modifier.weight(1f).clickable { go(2) }) {
                    Badge(Icons.Outlined.Inventory2, low.isNotEmpty())
                    Label("${low.size} produk")
                    Hint("Stok ≤ 5 gelas")
                }
            }
        }
        item {
            if (book.products.none { it.active }) {
                Primary("Siapkan produk pertama", Icons.Outlined.Add) { go(2) }
            } else Primary("Catat penjualan", Icons.Outlined.AddShoppingCart) { go(1) }
        }
        item { WeekGraph(book, day) }
        today.ranking.firstOrNull()?.let { best ->
            item { Tile { Hint("Terlaris hari ini"); Label("${best.first} · ${best.second} gelas") } }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Label("Hari ini")
                TextButton({ go(4) }) { Text("Lihat laporan") }
            }
        }
        history(today.rows.take(6), edit)
    }
}

@Composable
fun WeekGraph(book: Book, day: LocalDate) {
    val week = remember(book, day) {
        (6 downTo 0).map { offset ->
            val date = day.minusDays(offset.toLong())
            date to book.daily(date).filter { it.type == SALE }.sumOf { it.amount() }
        }
    }
    val top = week.maxOf { it.second }.coerceAtLeast(1L)
    Tile {
        Label("Penjualan 7 hari")
        Hint("Total " + money(week.sumOf { it.second }))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            week.forEach { (date, value) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(84.dp).width(22.dp).background(colors.surfaceVariant, CircleShape),
                        contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight(value.toFloat() / top)
                            .background(if (date == day) Color(0xFFF4AA40) else colors.primary, CircleShape))
                    }
                    Hint(date.pretty("EEE"))
                }
            }
        }
    }
}

@Composable
fun Cash(book: Book, today: LocalDate, add: (String, LocalDate) -> Unit, edit: (Entry) -> Unit) {
    var day by remember(today) { mutableStateOf(today) }
    val summary = Summary(book.daily(day))
    Page {
        item { Heading("Kas harian", "Penjualan otomatis masuk ke kas.") }
        item { DateButton(day) { day = it } }
        item { TotalCard("Selisih kas", summary) }
        item { Primary("Catat pengeluaran", Icons.Outlined.NorthEast) { add(EXPENSE, day) } }
        item {
            OutlinedButton({ add(INCOME, day) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                Text("Tambah pemasukan lain")
            }
        }
        item { Label("Riwayat kas"); Hint("Ketuk transaksi untuk mengoreksi atau menghapus.") }
        history(summary.rows, edit)
    }
}

@Composable
fun Reports(book: Book, period: YearMonth, change: (YearMonth) -> Unit, edit: (Entry) -> Unit, export: () -> Unit) {
    val summary = remember(book, period) { Summary(book.month(period)) }
    Page {
        item { Heading("Laporan", "Rekap per bulan kalender") }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                IconButton({ change(period.minusMonths(1)) }) { Icon(Icons.Outlined.ChevronLeft, "Bulan lalu") }
                Label(period.pretty())
                IconButton({ change(period.plusMonths(1)) }, enabled = period < YearMonth.now()) {
                    Icon(Icons.Outlined.ChevronRight, "Bulan berikutnya")
                }
            }
        }
        item { TotalCard("Selisih kas bulan ini", summary) }
        item {
            Tile {
                Hint("Margin kotor · ${summary.cups} gelas terjual")
                Label(money(summary.margin))
                Hint("Penjualan dikurangi modal per gelas. Pengeluaran kas dihitung terpisah.")
                summary.ranking.forEach { (name, count) ->
                    Row {
                        Text(name, Modifier.weight(1f))
                        Text("$count gelas", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item { Primary("Ekspor CSV · ${period.pretty()}", Icons.Outlined.FileDownload, true, export) }
        item { Label("${summary.rows.size} catatan"); Hint("Ketuk catatan untuk melihat detail.") }
        history(summary.rows, edit)
    }
}
