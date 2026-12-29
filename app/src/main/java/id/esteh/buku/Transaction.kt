package id.esteh.buku

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate

@Composable
fun TransactionDetail(vm: ShopModel, row: Entry, close: () -> Unit, edit: () -> Unit) {
    val open = vm.book.pendingTicket(row)
    var cancelling by remember { mutableStateOf(false) }
    var all by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    val back = { if (cancelling) cancelling = false else close() }
    BackHandler(onBack = back)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(back) { Icon(Icons.Outlined.ChevronLeft, "Kembali") }
            Label(if (cancelling) "Konfirmasi pembatalan" else "Detail transaksi")
        }
        Spacer(Modifier.height(14.dp))
        key(cancelling) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (cancelling) {
                    if (open.size > 1) {
                        Segments(listOf("Item ini", "Satu pesanan"), if (all) 1 else 0) { all = it == 1 }
                    }
                    Tile { CancellationInfo(row, if (all) open else listOf(row)) }
                    Tile {
                        Label("Alasan pembatalan")
                        Hint("Opsional. Pilih alasan atau tulis sendiri.")
                        val options = listOf("Salah input", "Pembeli batal", "Transaksi ganda", "Alasan lain")
                        var selection by remember { mutableStateOf(options.firstOrNull { it == reason }
                            ?: if (reason.isNotEmpty()) "Alasan lain" else "") }
                        options.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { option ->
                                    FilterChip(selection == option, {
                                        selection = if (selection == option) "" else option
                                        reason = if (selection == "Alasan lain") "" else selection
                                    }, label = { Text(option) })
                                }
                            }
                        }
                        if (selection == "Alasan lain") OutlinedTextField(reason,
                            { reason = it.take(150) }, label = { Text("Tulis alasan") }, maxLines = 4)
                    }
                    Hint("Catatan tetap ada di riwayat. Pembatalan tidak bisa diurungkan.")
                } else {
                    Tile { ReceiptInfo(row, open) }
                    if (!row.cancelled()) {
                        Primary("Edit catatan", Icons.Outlined.Edit, click = edit)
                        OutlinedButton({ cancelling = true }, Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error)) {
                            Icon(Icons.Outlined.Block, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Batalkan transaksi")
                        }
                    }
                }
            }
        }
        if (cancelling) {
            Button({
                val cancelAll = all
                val explanation = reason
                vm.runTask("Transaksi dibatalkan", close) { cancel(row.id, cancelAll, explanation) }
            }, enabled = !vm.busy, colors = ButtonDefaults.buttonColors(containerColor = colors.error),
                shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                Text("Ya, batalkan", fontWeight = FontWeight.Bold)
            }
        } else TextButton(close, Modifier.fillMaxWidth()) { Text("Tutup") }
    }
}

@Composable
private fun CancellationInfo(row: Entry, targets: List<Entry>) {
    targets.forEach {
        Text(if (row.type == SALE) "${it.category} · ${it.label} × ${it.qty}" else it.label,
            fontWeight = FontWeight.SemiBold)
    }
    val value = money(targets.sumOf { it.amount() })
    Text(when (row.type) {
        SALE -> "Stok kembali ${targets.sumOf { it.qty.toLong() }} gelas. Pemasukan berkurang $value."
        EXPENSE -> "Pengeluaran berkurang $value."
        else -> "Pemasukan berkurang $value."
    })
}

@Composable
private fun ReceiptInfo(row: Entry, open: List<Entry>) {
    val sale = row.type == SALE
    if (row.cancelled()) Pill("Dibatalkan", colors.errorContainer, colors.onErrorContainer)
    else Pill(if (sale) row.category else row.type)
    Label(row.label)
    Hint(LocalDate.parse(row.day).pretty("EEEE, d MMM yyyy") +
        if (row.recordedAt.isEmpty()) "" else " · " + row.recordedAt.substringAfter("T").take(5))
    if (sale) Hint("${row.qty} gelas × ${money(row.price)}")
    Text(money(row.amount()), color = colors.primary, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
    if (row.note.isNotBlank()) Hint(row.note)
    if (row.ticket.isNotBlank()) {
        Hint("Pesanan #${row.ticket.take(8).uppercase()}")
        if (!row.cancelled() && open.size > 1) Hint("${open.size} item aktif · ${money(open.sumOf { it.amount() })}")
    }
    if (row.cancelled()) {
        HorizontalDivider()
        Text("Dibatalkan ${row.cancelledAt.stamp()}")
        if (row.reason.isNotBlank()) Text(row.reason)
        Hint(if (sale) "Stok sudah dikembalikan. Nilai ini tidak dihitung dalam laporan."
             else "Nilai ini tidak dihitung dalam laporan.")
    }
}
