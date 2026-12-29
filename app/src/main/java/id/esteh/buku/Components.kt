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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.text.NumberFormat
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

val Green = Color(0xFF075848)
val Mint = Color(0xFFD3F3DE)
val Amber = Color(0xFFFFD081)
val colors @Composable get() = MaterialTheme.colorScheme
val indonesian = Locale("id", "ID")
fun money(value: Long) = "Rp" + NumberFormat.getIntegerInstance(indonesian).format(value)
fun LocalDate.pretty(pattern: String = "d MMM yyyy") = format(DateTimeFormatter.ofPattern(pattern, indonesian))
fun YearMonth.pretty() = atDay(1).pretty("MMMM yyyy")

@Composable
fun Heading(title: String, subtitle: String, action: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
            Hint(subtitle)
        }
        action()
    }
}

@Composable
fun Hint(value: String) = Text(value, color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)

@Composable
fun Label(value: String) = Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold)

@Composable
fun Tile(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.surface)
        .padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
fun Page(content: LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
fun Primary(label: String, icon: ImageVector, enabled: Boolean = true, click: () -> Unit) {
    Button(onClick = click, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(16.dp)) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontWeight = FontWeight.Bold)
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
    Column(Modifier.fillMaxWidth().background(Green, RoundedCornerShape(26.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(prefix, color = Mint, fontSize = 14.sp)
        Text(money(summary.net), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp)
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Color.White.copy(alpha = 0.2f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Masuk" to summary.income, "Keluar" to summary.outgoing).forEachIndexed { i, pair ->
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val tone = if (i == 0) Mint else Amber
                        Icon(if (i == 0) Icons.Outlined.SouthWest else Icons.Outlined.NorthEast,
                            null, Modifier.size(16.dp), tint = tone)
                        Text(" " + pair.first, fontSize = 13.sp, color = tone)
                    }
                    Text(money(pair.second), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

fun LazyListScope.history(rows: List<Entry>, edit: (Entry) -> Unit) {
    if (rows.isEmpty()) item { Tile { Hint("Belum ada transaksi pada periode ini.") } }
    items(rows, key = { "row-${it.id}" }) { e ->
        val expense = e.type == EXPENSE
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.surface)
            .clickable { edit(e) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Badge(when (e.type) {
                SALE -> Icons.Outlined.LocalCafe
                EXPENSE -> Icons.Outlined.NorthEast
                else -> Icons.Outlined.SouthWest
            }, expense)
            Column(Modifier.weight(1f)) {
                Text(e.label, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Hint(LocalDate.parse(e.day).pretty("d MMM") + " · " +
                    if (e.type == SALE) "${e.qty} gelas" else e.type)
                if (e.note.isNotBlank()) Hint(e.note)
            }
            Text((if (expense) "−" else "+") + money(e.amount()),
                color = if (expense) colors.error else colors.primary, fontWeight = FontWeight.Bold,
                modifier = Modifier.widthIn(max = 150.dp), fontSize = 14.sp)
        }
    }
}

@Composable
fun DateButton(date: LocalDate, update: (LocalDate) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(onClick = {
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
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = { Text(message) },
        confirmButton = { Button(approve) { Text(action) } },
        dismissButton = { TextButton(close) { Text("Batal") } })
}
