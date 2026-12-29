package id.esteh.buku

import android.app.Application
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.*
import java.time.*

class MainActivity : ComponentActivity() {
    private val vm by viewModels<ShopModel>()
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        setContent {
            val theme = if (isSystemInDarkTheme()) darkColorScheme(
                primary = Color(0xFF91DBC0), primaryContainer = Color(0xFF135743),
                onPrimaryContainer = Color(0xFFE0FFF1), secondaryContainer = Color(0xFF285844),
                onSecondaryContainer = Color.White, surface = Color(0xFF19251F),
                background = Color(0xFF101914), surfaceVariant = Color(0xFF273831),
                onSurfaceVariant = Color(0xFFBDCFC5)
            ) else lightColorScheme(
                primary = Green, onPrimary = Color.White, primaryContainer = Mint,
                onPrimaryContainer = Green, secondaryContainer = Mint, onSecondaryContainer = Green,
                surface = Color.White, background = Color(0xFFF6F7F1),
                onSurface = Color(0xFF192F28), onBackground = Color(0xFF192F28),
                surfaceVariant = Color(0xFFEFF3EC), onSurfaceVariant = Color(0xFF52675E)
            )
            MaterialTheme(colorScheme = theme) { App(vm) }
        }
    }
}

class ShopModel(app: Application) : AndroidViewModel(app) {
    private val db = Room.databaseBuilder(app, EstehDb::class.java, "esteh.db").build()
    private val dao = db.ledger()
    private val resolver = app.contentResolver
    var book by mutableStateOf(Book())
        private set
    var busy by mutableStateOf(false)
        private set
    var pending by mutableStateOf<Book?>(null)
    var exportMonth = YearMonth.now()
    init { runTask { } }

    fun notifyUser(message: String) {
        Toast.makeText(getApplication<Application>(), message, Toast.LENGTH_LONG).show()
    }

    fun runTask(message: String = "", done: () -> Unit = {}, task: Ledger.() -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                book = withContext(Dispatchers.IO) {
                    dao.task()
                    dao.snapshot()
                }
                done()
                if (message.isNotBlank()) notifyUser(message)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notifyUser(if (e is IllegalArgumentException) e.message ?: "Masukan tidak valid"
                    else "Gagal memproses data. Periksa berkas atau ruang penyimpanan.")
            } finally { busy = false }
        }
    }

    fun export(uri: Uri, month: YearMonth?) = runTask("Berkas disimpan") {
        val data = snapshot()
        val text = if (month == null) data.backup() else data.csv(month)
        requireNotNull(resolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(text) }
    }

    fun preview(uri: Uri) {
        var candidate: Book? = null
        runTask(done = { pending = candidate }) {
            requireNotNull(resolver.openInputStream(uri)).bufferedReader().use {
                candidate = parseBackup(it.readText())
            }
        }
    }
}

@Composable
fun App(vm: ShopModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var monthString by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(monthString)
    var modal by remember { mutableStateOf("") }
    var product by remember { mutableStateOf<Product?>(null) }
    var cashDay by remember { mutableStateOf(LocalDate.now()) }
    var row by remember { mutableStateOf<Entry?>(null) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            delay(15000)
        }
    }
    val csv = rememberLauncherForActivityResult(CreateDocument("text/csv")) {
        if (it != null) vm.export(it, vm.exportMonth)
    }
    val backup = rememberLauncherForActivityResult(CreateDocument("application/json")) {
        if (it != null) vm.export(it, null)
    }
    val open = rememberLauncherForActivityResult(OpenDocument()) { if (it != null) vm.preview(it) }
    val labels = listOf("Beranda", "Kasir", "Produk", "Kas", "Laporan")
    val icons = listOf(Icons.Outlined.Home, Icons.Outlined.ShoppingBag, Icons.Outlined.Inventory2,
        Icons.Outlined.AccountBalanceWallet, Icons.Outlined.BarChart)
    val close = { modal = "" }
    val editProduct: (Product?) -> Unit = { product = it; modal = "product" }
    val editEntry: (Entry) -> Unit = { row = it; modal = "entry" }
    val book = vm.book
    Scaffold(bottomBar = {
        NavigationBar(containerColor = colors.surface, tonalElevation = 0.dp) {
            labels.forEachIndexed { i, label ->
                NavigationBarItem(tab == i, { tab = i }, icon = { Icon(icons[i], null) },
                    label = { Text(label, maxLines = 1) })
            }
        }
    }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize().imePadding()) {
            when (tab) {
                0 -> Home(book, today, { tab = it }, editEntry) { modal = "data" }
                1 -> Checkout(vm, today) { tab = 2 }
                2 -> Catalog(book, editProduct) { product = it; modal = "stock" }
                3 -> Cash(book, today, { type, date -> row = null; cashDay = date; modal = type }, editEntry)
                4 -> Reports(book, month, { monthString = it.toString() }, editEntry) {
                    vm.exportMonth = month
                    csv.launch("Esteh-$month.csv")
                }
            }
            if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
    when (modal) {
        "product" -> ProductForm(vm, product, close)
        "stock" -> StockForm(vm, requireNotNull(product), close)
        "entry", INCOME, EXPENSE -> EntryForm(vm, row, row?.type ?: modal, cashDay, close) {
            modal = "delete"
        }
        "delete" -> Confirm("Hapus catatan?", if (row?.type == SALE)
            "Stok ${row?.label} akan bertambah ${row?.qty} gelas." else "Catatan ini akan dihapus.",
            "Hapus", close) { vm.runTask("Catatan dihapus", close) { remove(requireNotNull(row).id) } }
        "data" -> AlertDialog(onDismissRequest = close, title = { Text("Cadangan lokal") },
            text = {
                Column {
                    Text("Simpan semua produk, stok, dan transaksi ke berkas JSON pribadi sebelum mengganti HP atau memasang versi baru.")
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { close(); backup.launch("Cadangan-Esteh-$today.json") }) {
                        Text("Buat cadangan")
                    }
                    TextButton(onClick = { close(); open.launch(arrayOf("*/*")) }) { Text("Pulihkan dari berkas") }
                }
            }, confirmButton = { TextButton(close) { Text("Tutup") } })
    }
    vm.pending?.let { data ->
        val dismiss = { vm.pending = null }
        Confirm("Ganti seluruh data?", "Cadangan berisi ${data.products.size} produk dan ${data.entries.size} catatan. Data saat ini akan diganti dan tidak bisa dikembalikan tanpa cadangan.", "Pulihkan", dismiss) {
            vm.runTask("Cadangan dipulihkan", dismiss) { restore(data) }
        }
    }
}
