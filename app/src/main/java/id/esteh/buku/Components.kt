package id.esteh.buku

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.text.NumberFormat
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

val Green = Color(0xFF006654)
val Mint = Color(0xFFC9F5E3)
val Lime = Color(0xFFE1FA88)
val Peach = Color(0xFFFFD4A3)
val colors @Composable get() = MaterialTheme.colorScheme
val indonesian = Locale("id", "ID")
fun money(value: Long) = (if (value < 0) "−Rp" else "Rp") +
    NumberFormat.getIntegerInstance(indonesian).format(kotlin.math.abs(value))
fun LocalDate.pretty(pattern: String = "d MMM yyyy") = format(DateTimeFormatter.ofPattern(pattern, indonesian))
fun YearMonth.pretty() = atDay(1).pretty("MMMM yyyy")
fun String.stamp() = LocalDateTime.parse(this).format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", indonesian))

@Composable
fun Heading(title: String, subtitle: String, action: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp)
            Hint(subtitle)
        }
        action()
    }
}

@Composable
fun Hint(value: String, modifier: Modifier = Modifier) = Text(value, modifier, color = colors.onSurfaceVariant,
    fontSize = 13.sp, lineHeight = 18.sp)

@Composable
fun Label(value: String, modifier: Modifier = Modifier) = Text(value, modifier, fontSize = 17.sp, lineHeight = 22.sp,
    fontWeight = FontWeight.Bold, letterSpacing = (-.3).sp)

@Composable
fun Pill(label: String, bg: Color = colors.primaryContainer, ink: Color = colors.onPrimaryContainer) {
    Text(label, Modifier.background(bg, RoundedCornerShape(12.dp)).padding(horizontal = 9.dp, vertical = 4.dp),
        fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = ink, maxLines = 1,
        overflow = TextOverflow.Ellipsis)
}

@Composable
fun Tile(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp)).background(colors.surface)
        .border(1.dp, colors.outline.copy(alpha = .11f), RoundedCornerShape(23.dp))
        .padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
fun Page(content: LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
}

@Composable
fun Primary(label: String, icon: ImageVector, enabled: Boolean = true, click: () -> Unit) {
    Button(onClick = click, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(18.dp)) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun Badge(icon: ImageVector, alert: Boolean = false) {
    Box(Modifier.size(42.dp).background(if (alert) colors.errorContainer else colors.primaryContainer,
        RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (alert) colors.onErrorContainer else colors.onPrimaryContainer)
    }
}

@Composable
fun TotalCard(prefix: String, summary: Summary) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF073832), Green, Color(0xFF067E68))))) {
        Box(Modifier.align(Alignment.TopEnd).offset(46.dp, (-54).dp).size(180.dp)
            .background(Color.White.copy(alpha = .07f), CircleShape))
        Box(Modifier.align(Alignment.TopEnd).offset(16.dp, (-26).dp).size(128.dp)
            .background(Lime.copy(alpha = .12f), CircleShape))
        Column(Modifier.fillMaxWidth().padding(horizontal = 19.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(prefix, color = Mint, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    val balance = money(summary.net)
                    Text(balance, color = Color.White, fontSize = when {
                        balance.length > 13 -> 21.sp
                        balance.length > 10 -> 25.sp
                        else -> 32.sp
                    }, fontWeight = FontWeight.ExtraBold, lineHeight = 37.sp, letterSpacing = (-.8).sp)
                }
                DrinkArt(0, Modifier.size(80.dp))
            }
            HorizontalDivider(Modifier.padding(top = 5.dp, bottom = 12.dp), color = Color.White.copy(alpha = .22f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Pemasukan" to summary.income, "Pengeluaran" to summary.outgoing).forEachIndexed { i, pair ->
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val tone = if (i == 0) Lime else Peach
                            Icon(if (i == 0) Icons.Outlined.SouthWest else Icons.Outlined.NorthEast,
                                null, Modifier.size(17.dp), tint = tone)
                            Text(" " + pair.first, fontSize = 13.sp, color = tone)
                        }
                        Text(money(pair.second), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun Segments(options: List<String>, index: Int, select: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().background(colors.surfaceVariant, RoundedCornerShape(16.dp)).padding(4.dp)) {
        options.forEachIndexed { i, option ->
            val active = i == index
            Box(Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                .background(if (active) colors.surface else Color.Transparent)
                .clickable { select(i) }.heightIn(min = 40.dp).padding(4.dp),
                contentAlignment = Alignment.Center) {
                Text(option, color = if (active) colors.primary else colors.onSurfaceVariant, fontSize = 13.sp,
                    lineHeight = 16.sp, textAlign = TextAlign.Center,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

fun LazyListScope.history(rows: List<Entry>, edit: (Entry) -> Unit, correct: ((Entry) -> Unit)? = null) {
    if (rows.isEmpty()) item { Tile { Hint("Tidak ada transaksi di sini.") } }
    items(rows, key = { "row-${it.id}" }) { e ->
        val expense = e.type == EXPENSE
        val cancelled = e.cancelled()
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(colors.surface)
            .clickable { edit(e) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Badge(when {
                cancelled -> Icons.Outlined.Block
                e.type == SALE -> Icons.Outlined.LocalCafe
                expense -> Icons.Outlined.NorthEast
                else -> Icons.Outlined.SouthWest
            }, expense || cancelled)
            Column(Modifier.weight(1f)) {
                Text(e.label, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Hint(LocalDate.parse(e.day).pretty("d MMM") +
                    (if (e.recordedAt.isEmpty()) "" else " · " + e.recordedAt.substringAfter("T").take(5)))
                if (e.type == SALE) Hint("${e.category} · ${e.qty} gelas")
                else if (e.note.isNotBlank()) Hint(e.note)
            }
            Column(Modifier.widthIn(max = 136.dp), horizontalAlignment = Alignment.End) {
                Text((if (expense) "−" else "+") + money(e.amount()),
                    color = if (cancelled) colors.onSurfaceVariant else if (expense) colors.error else colors.primary,
                    fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    textDecoration = if (cancelled) TextDecoration.LineThrough else TextDecoration.None)
                if (cancelled) Pill("Dibatalkan", colors.errorContainer, colors.onErrorContainer)
                else Hint(if (e.type == SALE) e.note else e.type)
            }
            if (correct != null && !cancelled) IconButton({ correct(e) }, Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Edit, "Edit ${e.label}", Modifier.size(20.dp), tint = colors.primary)
            }
        }
    }
}

@Composable
fun DateButton(date: LocalDate, update: (LocalDate) -> Unit) {
    val context = LocalContext.current
    FilledTonalButton(onClick = {
        DatePickerDialog(context, { _, y, m, d -> update(LocalDate.of(y, m + 1, d)) },
            date.year, date.monthValue - 1, date.dayOfMonth).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }.show()
    }) {
        Icon(Icons.Outlined.DateRange, null, Modifier.size(18.dp))
        Text("  " + date.pretty())
    }
}

@Composable
fun Confirm(title: String, message: String, action: String, close: () -> Unit, approve: () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = {
        Text(message, Modifier.verticalScroll(rememberScrollState()))
    }, confirmButton = { Button(approve) { Text(action) } },
        dismissButton = { TextButton(close) { Text("Kembali") } })
}
