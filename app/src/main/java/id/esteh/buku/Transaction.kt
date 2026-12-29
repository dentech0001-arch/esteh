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
    val sale = row.type == SALE
    val open = vm.book.pendingTicket(row)
    var cancelling by remember { mutableStateOf(false) }
    var all by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    val targets = if (all) open else listOf(row)
    val back = { cancelling = false }
    if (cancelling) {
        AlertDialog(onDismissRequest = back, title = { Text("Konfirmasi pembatalan") }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (open.size > 1) {
                    Segments(listOf("Item ini", "Satu pesanan"), if (all) 1 else 0) { all = it == 1 }
                }
                targets.forEach {
                    Text(if (sale) "${it.category} · ${it.label} × ${it.qty}" else it.label,
                        fontWeight = FontWeight.SemiBold)
                }
                val value = money(targets.sumOf { it.amount() })
                Text(when (row.type) {
                    SALE -> "Stok kembali ${targets.sumOf { it.qty.toLong() }} gelas. Pemasukan berkurang $value."
                    EXPENSE -> "Pengeluaran berkurang $value."
                    else -> "Pemasukan berkurang $value."
                })
                OutlinedTextField(reason, { reason = it.take(150) }, label = { Text("Alasan (opsional)") },
                    placeholder = { Text("Misalnya, salah input") }, maxLines = 4)
                Hint("Catatan tetap ada di riwayat. Pembatalan tidak bisa diurungkan.")
            }
        }, confirmButton = {
            Button({
                val cancelAll = all
                val explanation = reason
                vm.runTask("Transaksi dibatalkan", close) { cancel(row.id, cancelAll, explanation) }
            }, enabled = !vm.busy, colors = ButtonDefaults.buttonColors(containerColor = colors.error)) {
                Text("Ya, batalkan")
            }
        }, dismissButton = { TextButton(back) { Text("Kembali") } })
        return
    }
    AlertDialog(onDismissRequest = close, title = { Text("Detail transaksi") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            } else {
                OutlinedButton({ cancelling = true }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error)) {
                    Icon(Icons.Outlined.Block, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Batalkan transaksi")
                }
            }
        }
    }, confirmButton = { Button(close) { Text("Tutup") } }, dismissButton = {
        if (!row.cancelled()) TextButton(edit) { Text("Edit catatan") }
    })
}
