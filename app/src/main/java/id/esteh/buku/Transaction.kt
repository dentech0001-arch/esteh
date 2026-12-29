package id.esteh.buku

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
    // Keep detail and confirmation in a single window, including when the keyboard opens.
    AlertDialog(
        onDismissRequest = back,
        title = { Text(if (cancelling) "Konfirmasi pembatalan" else "Detail transaksi") },
        text = {
            key(cancelling) {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (cancelling) {
                        if (open.size > 1) {
                            Segments(listOf("Item ini", "Satu pesanan"), if (all) 1 else 0) { all = it == 1 }
                        }
                        CancellationInfo(row, if (all) open else listOf(row))
                        OutlinedTextField(reason, { reason = it.take(150) }, label = { Text("Alasan (opsional)") },
                            placeholder = { Text("Misalnya, salah input") }, maxLines = 4)
                        Hint("Catatan tetap ada di riwayat. Pembatalan tidak bisa diurungkan.")
                    } else {
                        ReceiptInfo(row, open)
                        if (!row.cancelled()) {
                            OutlinedButton({ cancelling = true }, Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error)) {
                                Icon(Icons.Outlined.Block, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Batalkan transaksi")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!cancelling) Button(close) { Text("Tutup") }
            else Button({
                val cancelAll = all
                val explanation = reason
                vm.runTask("Transaksi dibatalkan", close) { cancel(row.id, cancelAll, explanation) }
            }, enabled = !vm.busy, colors = ButtonDefaults.buttonColors(containerColor = colors.error)) {
                Text("Ya, batalkan")
            }
        },
        dismissButton = {
            if (cancelling) TextButton(back) { Text("Kembali") }
            else if (!row.cancelled()) TextButton(edit) { Text("Edit catatan") }
        }
    )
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
