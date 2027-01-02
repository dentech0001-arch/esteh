package id.esteh.buku

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.UUID

const val MAX_STOCK = 999_999
const val MAX_AMOUNT = 999_999_999L
const val SALE = "Penjualan"
const val EXPENSE = "Pengeluaran"
const val INCOME = "Pemasukan"
const val OTHER = 4L
const val OTHER_NAME = "Lainnya"

@Entity
data class DrinkCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val style: Int
) {
    fun validate() {
        require(name.isNotBlank() && name.length <= 32 && name == name.trim()) { "Periksa nama kategori" }
        require(!name.equals("Semua", true) && style in 0..5) { "Pilih nama dan warna yang berbeda" }
        require(id != OTHER || name == OTHER_NAME) { "Kategori Lainnya dipakai saat impor" }
    }
}

val startingCategories = listOf(
    DrinkCategory(1, "Es Teh", 0), DrinkCategory(2, "Kopi", 1),
    DrinkCategory(3, "Pop Ice", 2), DrinkCategory(OTHER, OTHER_NAME, 3)
)

@Entity
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val price: Long,
    val cost: Long,
    val stock: Int,
    val active: Boolean = true,
    @ColumnInfo(defaultValue = "4") val categoryId: Long = OTHER,
    @ColumnInfo(defaultValue = "''") val photo: String = "",
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false
) {
    fun validate() {
        require(name.isNotBlank() && name.length <= 60) { "Periksa nama produk" }
        require(price in 1..MAX_AMOUNT && cost in 0..MAX_AMOUNT) { "Periksa harga dan modal" }
        require(stock in 0..MAX_STOCK) { "Stok harus antara 0 dan 999.999" }
        require(photo.length <= MAX_PHOTO_LENGTH) { "Ukuran foto terlalu besar" }
        require(!archived || !active) { "Produk arsip tidak bisa tampil di kasir" }
    }
}

// A ticket groups rows sold together. An empty ticket marks a legacy or stand-alone row.
@Entity
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: String,
    val type: String,
    val label: String,
    val price: Long,
    val qty: Int = 1,
    val productId: Long = 0,
    val cost: Long = 0,
    val note: String = "",
    @ColumnInfo(defaultValue = "''") val category: String = "",
    @ColumnInfo(defaultValue = "''") val ticket: String = "",
    @ColumnInfo(defaultValue = "''") val recordedAt: String = "",
    @ColumnInfo(defaultValue = "''") val cancelledAt: String = "",
    @ColumnInfo(defaultValue = "''") val reason: String = ""
) {
    fun amount() = price * qty
    fun cancelled() = cancelledAt.isNotEmpty()

    fun validate() {
        val date = LocalDate.parse(day)
        require(date.year in 1900..9999 && date.toString() == day)
        require(label.isNotBlank() && label.length <= 80 && note.length <= 250) { "Periksa keterangan" }
        require(price in 1..MAX_AMOUNT && cost in 0..MAX_AMOUNT) { "Nominal tidak valid" }
        require(if (type == SALE) productId > 0 && qty in 1..MAX_STOCK
            else type in listOf(INCOME, EXPENSE) && qty == 1 && productId == 0L && cost == 0L && ticket.isEmpty())
        require(category.length <= 32 && reason.length <= 150 && (cancelled() || reason.isEmpty()))
        if (ticket.isNotEmpty()) UUID.fromString(ticket)
        if (cancelled()) LocalDateTime.parse(cancelledAt)
        if (recordedAt.isNotEmpty()) LocalDateTime.parse(recordedAt)
    }
}

data class Book(
    val products: List<Product> = emptyList(),
    val entries: List<Entry> = emptyList(),
    val categories: List<DrinkCategory> = startingCategories
) {
    fun month(period: YearMonth) = entries.filter { it.day.startsWith("$period-") }
    fun daily(day: LocalDate) = entries.filter { it.day == day.toString() }
    fun category(id: Long) = categories.first { it.id == id }
    fun pendingTicket(row: Entry) = entries.filter {
        !it.cancelled() && (it.id == row.id || (row.ticket.isNotEmpty() && it.ticket == row.ticket))
    }
    fun validate() {
        fun validIds(ids: List<Long>) = ids.all { it in 1 until Long.MAX_VALUE } && ids.distinct().size == ids.size
        require(validIds(categories.map { it.id }) && categories.any { it.id == OTHER })
        categories.forEach { it.validate() }
        require(categories.distinctBy { it.name.lowercase() }.size == categories.size)
        val categoryIds = categories.map { it.id }.toSet()
        val ids = products.map { it.id }.toSet()
        require(validIds(products.map { it.id }) && validIds(entries.map { it.id }))
        products.forEach {
            it.validate()
            require(it.categoryId in categoryIds)
            if (it.photo.isNotEmpty()) checkPhoto(it.photo)
        }
        entries.forEach {
            it.validate()
            require(it.type != SALE || it.productId in ids)
        }
    }
}

class Summary(val rows: List<Entry>) {
    val valid = rows.filterNot { it.cancelled() }
    val income = valid.filter { it.type != EXPENSE }.sumOf { it.amount() }
    val outgoing = valid.filter { it.type == EXPENSE }.sumOf { it.amount() }
    val net = income - outgoing
    val sales = valid.filter { it.type == SALE }
    val cups = sales.sumOf { it.qty.toLong() }
    val margin = sales.sumOf { (it.price - it.cost) * it.qty }
    val ranking = sales.groupBy { it.productId }.values.map { group ->
        group.first().let { "${it.label} · ${it.category.ifBlank { OTHER_NAME }}" } to group.sumOf { it.qty.toLong() }
    }.sortedByDescending { it.second }
    val categorySales = sales.groupBy { it.category.ifBlank { OTHER_NAME } }.map { (name, group) ->
        CategoryTotal(name, group.sumOf { it.qty.toLong() }, group.sumOf { it.amount() })
    }.sortedByDescending { it.amount }
}
data class CategoryTotal(val name: String, val cups: Long, val amount: Long)

private fun now() = LocalDateTime.now().withNano(0).toString()

@Dao
abstract class Ledger {
    @Query("SELECT * FROM DrinkCategory ORDER BY (id = 4), id")
    protected abstract fun categories(): List<DrinkCategory>
    @Query("SELECT * FROM Product ORDER BY active DESC, name COLLATE NOCASE")
    abstract fun products(): List<Product>
    @Query("SELECT * FROM Entry ORDER BY day DESC, id DESC")
    abstract fun entries(): List<Entry>
    @Query("SELECT * FROM Product WHERE id=:id")
    abstract fun product(id: Long): Product?
    @Query("SELECT * FROM Entry WHERE id=:id")
    abstract fun entry(id: Long): Entry?
    @Query("SELECT * FROM Entry WHERE ticket=:ticket AND cancelledAt=''")
    protected abstract fun openRows(ticket: String): List<Entry>
    @Upsert protected abstract fun writeProduct(product: Product)
    @Upsert protected abstract fun writeEntry(entry: Entry)
    @Upsert protected abstract fun writeCategory(category: DrinkCategory)
    @Delete protected abstract fun deleteEntry(entry: Entry)
    @Delete protected abstract fun deleteProduct(product: Product)
    @Query("SELECT EXISTS(SELECT 1 FROM Entry WHERE productId=:id)")
    protected abstract fun hasHistory(id: Long): Boolean
    @Query("DELETE FROM DrinkCategory WHERE id=:id") protected abstract fun dropCategory(id: Long)
    @Query("DELETE FROM DrinkCategory") protected abstract fun clearCategories()
    @Query("DELETE FROM Product") protected abstract fun clearProducts()
    @Query("DELETE FROM Entry") protected abstract fun clearEntries()

    private fun catalog() = categories().ifEmpty {
        startingCategories.onEach { writeCategory(it) }
    }

    @Transaction
    open fun snapshot() = Book(products(), entries(), catalog())

    @Transaction
    open fun saveCategory(value: DrinkCategory) {
        value.validate()
        val current = catalog()
        require(value.id == 0L || current.any { it.id == value.id })
        require(current.none { it.id != value.id && it.name.equals(value.name, true) }) {
            "Nama kategori sudah ada"
        }
        writeCategory(value)
    }

    @Transaction
    open fun removeCategory(id: Long) {
        require(id != OTHER) { "Kategori Lainnya harus tetap ada" }
        val related = products().filter { it.categoryId == id }
        require(related.all { it.archived }) { "Pindahkan semua produk di kategori ini dulu" }
        related.forEach { writeProduct(it.copy(categoryId = OTHER)) }
        dropCategory(id)
    }

    @Transaction
    open fun save(product: Product) {
        product.validate()
        require(!product.archived && (product.id == 0L || this.product(product.id) != null)) { "Produk tidak ditemukan" }
        if (product.photo.isNotEmpty()) checkPhoto(product.photo)
        require(catalog().any { it.id == product.categoryId }) { "Pilih kategori" }
        require(products().none {
            !it.archived && it.id != product.id && it.categoryId == product.categoryId && it.name.equals(product.name, true)
        }) { "Varian ini sudah ada di kategori tersebut" }
        writeProduct(product)
    }

    // Preserve the product id and its stock for edits and cancellations of old sales.
    @Transaction
    open fun removeProduct(id: Long) {
        val current = requireNotNull(product(id)) { "Produk tidak ditemukan" }
        if (hasHistory(id)) writeProduct(current.copy(active = false, archived = true))
        else deleteProduct(current)
    }

    @Transaction
    open fun moveProducts(ids: Set<Long>, target: Long) {
        require(ids.isNotEmpty() && catalog().any { it.id == target })
        val all = products().filterNot { it.archived }
        val changed = all.filter { it.id in ids }
        require(changed.size == ids.size)
        val names = all.filter { it.id in ids || it.categoryId == target }.map { it.name.lowercase() }
        require(names.toSet().size == names.size) { "Ada nama varian yang sama di kategori tujuan" }
        changed.forEach { writeProduct(it.copy(categoryId = target)) }
    }

    private fun adjust(id: Long, delta: Int) {
        val p = requireNotNull(product(id)) { "Produk tidak ditemukan" }
        val next = p.copy(stock = p.stock + delta)
        require(next.stock >= 0) { "Stok ${p.name} hanya ${p.stock}" }
        next.validate()
        writeProduct(next)
    }

    @Transaction
    open fun sell(day: LocalDate, quantities: Map<Long, Int>, recap: Boolean) {
        require(!day.isAfter(LocalDate.now())) { "Tanggal belum terjadi" }
        require(quantities.isNotEmpty()) { "Pilih produk dahulu" }
        val groups = catalog().associateBy { it.id }
        val ticket = UUID.randomUUID().toString()
        val stamp = now()
        quantities.forEach { (id, count) ->
            val p = requireNotNull(product(id))
            require(p.active && count in 1..MAX_STOCK) { "Periksa produk dan jumlah" }
            val row = Entry(day = day.toString(), type = SALE, label = p.name, price = p.price,
                qty = count, productId = id, cost = p.cost, note = if (recap) "Rekap" else "Kasir",
                category = groups.getValue(p.categoryId).name, ticket = ticket, recordedAt = stamp)
            row.validate()
            adjust(id, -count)
            writeEntry(row)
        }
    }

    @Transaction
    open fun record(row: Entry) {
        val old = if (row.id == 0L) null else requireNotNull(entry(row.id)) { "Catatan tidak ditemukan" }
        require(!row.cancelled() && old?.cancelled() != true) { "Transaksi sudah dibatalkan" }
        require(old == null || (old.type == SALE) == (row.type == SALE)) { "Jenis catatan tidak sesuai" }
        val sameItem = old?.productId == row.productId
        val updated = if (row.type == SALE) {
            val item = requireNotNull(product(row.productId)) { "Produk tidak ditemukan" }
            require(sameItem || item.active) { "Pilih produk yang aktif" }
            // Keep the historical name and category unless correcting a wrong product.
            row.copy(label = if (sameItem) old!!.label else item.name,
                category = if (sameItem) old!!.category else catalog().first { it.id == item.categoryId }.name,
                ticket = old?.ticket ?: UUID.randomUUID().toString())
        } else row
        val saved = updated.copy(recordedAt = old?.recordedAt ?: now())
        saved.validate()
        require(!LocalDate.parse(saved.day).isAfter(LocalDate.now())) { "Tanggal belum terjadi" }
        if (saved.type == SALE) {
            if (sameItem) {
                if (old!!.qty != saved.qty) adjust(saved.productId, old.qty - saved.qty)
            } else {
                if (old != null) adjust(old.productId, old.qty)
                adjust(saved.productId, -saved.qty)
            }
        }
        writeEntry(saved)
    }

    // Re-read the ticket in the same transaction as the stock adjustments. Repeated taps
    // and partial cancellations must never credit the same stock twice.
    @Transaction
    open fun cancel(id: Long, wholeTicket: Boolean, reason: String) {
        val row = requireNotNull(entry(id)) { "Catatan tidak ditemukan" }
        require(!row.cancelled()) { "Transaksi sudah dibatalkan" }
        val targets = if (wholeTicket && row.ticket.isNotEmpty()) openRows(row.ticket) else listOf(row)
        val stamp = now()
        targets.forEach {
            val cancelled = it.copy(cancelledAt = stamp, reason = reason.trim())
            cancelled.validate()
            if (it.type == SALE) adjust(it.productId, it.qty)
            writeEntry(cancelled)
        }
    }

    @Transaction
    open fun remove(id: Long) {
        val row = requireNotNull(entry(id)) { "Catatan sudah dihapus" }
        require(!row.cancelled()) { "Riwayat pembatalan dipertahankan" }
        if (row.type == SALE) adjust(row.productId, row.qty)
        deleteEntry(row)
    }

    @Transaction
    open fun restore(book: Book) {
        book.validate()
        clearEntries()
        clearProducts()
        clearCategories()
        book.categories.forEach { writeCategory(it) }
        book.products.forEach { writeProduct(it) }
        book.entries.forEach { writeEntry(it) }
    }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE DrinkCategory (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, style INTEGER NOT NULL)")
        db.execSQL("ALTER TABLE Product ADD COLUMN categoryId INTEGER NOT NULL DEFAULT 4")
        for (field in listOf("category", "ticket", "recordedAt", "cancelledAt", "reason")) {
            db.execSQL("ALTER TABLE Entry ADD COLUMN $field TEXT NOT NULL DEFAULT ''")
        }
        db.execSQL("UPDATE Entry SET category='Lainnya' WHERE type='Penjualan'")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Product ADD COLUMN photo TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE Product ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
    }
}

@Database(entities = [Product::class, Entry::class, DrinkCategory::class], version = 3, exportSchema = false)
abstract class EstehDb : RoomDatabase() {
    abstract fun ledger(): Ledger
}
