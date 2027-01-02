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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.*
import java.time.*

class MainActivity : ComponentActivity() {
    private val vm by viewModels<ShopModel>()
    override fun onCreate(state: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(state)
        splash.setKeepOnScreenCondition { vm.opening }
        enableEdgeToEdge()
        setContent {
            EstehTheme { App(vm) }
        }
    }
}

@Composable
fun EstehTheme(content: @Composable () -> Unit) {
    val theme = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Color(0xFF91E4C8), onPrimary = Color(0xFF002E26),
        primaryContainer = Color(0xFF145546), onPrimaryContainer = Color(0xFFD0FDE9),
        secondaryContainer = Color(0xFF24493E), onSecondaryContainer = Mint,
        surface = Color(0xFF192923), background = Color(0xFF101B18),
        surfaceVariant = Color(0xFF283C35), onSurfaceVariant = Color(0xFFB8CCC2),
        surfaceContainerHigh = Color(0xFF1D302A),
        errorContainer = Color(0xFF662735), onErrorContainer = Color(0xFFFFD7E0)
    ) else lightColorScheme(
        primary = Green, onPrimary = Color.White, primaryContainer = Mint,
        onPrimaryContainer = Color(0xFF004C3D), secondaryContainer = Color(0xFFD9F5E7),
        onSecondaryContainer = Green, surface = Color.White, background = Color(0xFFF4F7F3),
        onSurface = Color(0xFF132D27), onBackground = Color(0xFF132D27),
        surfaceVariant = Color(0xFFE6EEE9), onSurfaceVariant = Color(0xFF536962),
        surfaceContainerHigh = Color.White, error = Color(0xFFAE2946),
        errorContainer = Color(0xFFFFE3E8), onErrorContainer = Color(0xFF90223B)
    )
    MaterialTheme(colorScheme = theme, content = content)
}

class ShopModel(app: Application) : AndroidViewModel(app) {
    private val db = Room.databaseBuilder(app, EstehDb::class.java, "esteh.db")
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
    private val dao = db.ledger()
    private val resolver = app.contentResolver
    private val preferences = app.getSharedPreferences("catalog", 0)
    var grid by mutableStateOf(preferences.getBoolean("grid", false))
        private set
    fun toggleGrid() {
        grid = !grid
        preferences.edit().putBoolean("grid", grid).apply()
    }
    var book by mutableStateOf(Book())
        private set
    var busy by mutableStateOf(false)
        private set
    var opening = true
        private set
    var pending by mutableStateOf<Book?>(null)
    var restoreCount by mutableIntStateOf(0)
    var exportMonth = YearMonth.now()
    init { runTask { } }

    override fun onCleared() {
        db.close()
    }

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
            } finally {
                opening = false
                busy = false
            }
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
    val editEntry: (Entry) -> Unit = { row = it; modal = "detail" }
    val book = vm.book
    val pages = key(vm.restoreCount) { rememberSaveableStateHolder() }
    Scaffold(bottomBar = {
        if (modal.isEmpty() || modal == "data") NavigationBar(containerColor = colors.surface, tonalElevation = 0.dp) {
            labels.forEachIndexed { i, label ->
                NavigationBarItem(tab == i, { tab = i }, icon = { Icon(icons[i], null) },
                    label = { Text(label, maxLines = 1) })
            }
        }
    }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize().imePadding()) {
            when (modal) {
                "detail" -> TransactionDetail(vm, requireNotNull(row), close) { modal = "entry" }
                "stock" -> StockForm(vm, requireNotNull(product), close)
                "entry", "delete", INCOME, EXPENSE, SALE ->
                    EntryForm(vm, row, row?.type ?: modal, cashDay, close) { modal = "delete" }
                else -> pages.SaveableStateProvider(tab) {
                    when (tab) {
                        0 -> Home(book, today, { tab = it }, editEntry) { modal = "data" }
                        1 -> Checkout(vm, today) { tab = 2 }
                        2 -> Catalog(vm) { product = it; modal = "stock" }
                        3 -> Cash(book, today, { type, date -> row = null; cashDay = date; modal = type }, editEntry) {
                            row = it; modal = "entry"
                        }
                        4 -> Reports(book, month, { monthString = it.toString() }, editEntry) {
                            vm.exportMonth = month
                            csv.launch("Koen-Tji-Tea-$month.csv")
                        }
                    }
                }
            }
            if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
    when (modal) {
        "delete" -> Confirm("Hapus catatan?", if (row?.type == SALE)
            "Stok ${row?.label} akan bertambah ${row?.qty} gelas." else "Catatan ini akan dihapus.",
            "Hapus", { modal = "entry" }) { vm.runTask("Catatan dihapus", close) { remove(requireNotNull(row).id) } }
        "data" -> AlertDialog(onDismissRequest = close, title = { Text("Cadangan lokal") },
            text = {
                Column {
                    Text("Simpan kategori, produk, foto, stok, dan transaksi di HP. Cadangan JSON dari Esteh dan Esteh 2 juga bisa dipulihkan.")
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { close(); backup.launch("Cadangan-Koen-Tji-Tea-$today.json") }) {
                        Text("Buat cadangan")
                    }
                    TextButton(onClick = { close(); open.launch(arrayOf("*/*")) }) { Text("Pulihkan dari berkas") }
                }
            }, confirmButton = { TextButton(close) { Text("Tutup") } })
    }
    vm.pending?.let { data ->
        val dismiss = { vm.pending = null }
        Confirm("Ganti seluruh data?", "Cadangan berisi ${data.products.size} produk, ${data.categories.size} kategori, dan ${data.entries.size} catatan. Data saat ini akan diganti dan tidak bisa dikembalikan tanpa cadangan.", "Pulihkan", dismiss) {
            vm.runTask("Cadangan dipulihkan", { dismiss(); vm.restoreCount++; tab = 0 }) { restore(data) }
        }
    }
}
