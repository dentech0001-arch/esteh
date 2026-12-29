package id.esteh.buku

import androidx.room.*
import java.time.LocalDate
import java.time.YearMonth

const val MAX_STOCK = 999_999
const val MAX_AMOUNT = 999_999_999L
const val SALE = "Penjualan"
const val EXPENSE = "Pengeluaran"
const val INCOME = "Pemasukan"

@Entity
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val price: Long,
    val cost: Long,
    val stock: Int,
    val active: Boolean = true
) {
    fun validate() {
        require(name.isNotBlank() && name.length <= 60) { "Periksa nama produk" }
        require(price in 1..MAX_AMOUNT && cost in 0..MAX_AMOUNT) { "Periksa harga dan modal" }
        require(stock in 0..MAX_STOCK) { "Stok harus antara 0 dan 999.999" }
    }
}

// Persist the receipt's name, selling price and unit cost even when the catalog changes.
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
    val note: String = ""
) {
    fun amount() = price * qty
    fun validate() {
        val date = LocalDate.parse(day)
        require(date.year in 1900..9999 && date.toString() == day)
        require(label.isNotBlank() && label.length <= 80 && note.length <= 250) { "Periksa keterangan" }
        require(price in 1..MAX_AMOUNT && cost in 0..MAX_AMOUNT) { "Nominal tidak valid" }
        require(if (type == SALE) productId > 0 && qty in 1..MAX_STOCK
            else type in listOf(INCOME, EXPENSE) && qty == 1 && productId == 0L && cost == 0L)
    }
}

data class Book(val products: List<Product> = emptyList(), val entries: List<Entry> = emptyList()) {
    fun month(period: YearMonth) = entries.filter { it.day.startsWith("$period-") }
    fun daily(day: LocalDate) = entries.filter { it.day == day.toString() }
}

data class Summary(val rows: List<Entry>) {
    val income = rows.filter { it.type != EXPENSE }.sumOf { it.amount() }
    val outgoing = rows.filter { it.type == EXPENSE }.sumOf { it.amount() }
    val net = income - outgoing
    val sales = rows.filter { it.type == SALE }
    val cups = sales.sumOf { it.qty.toLong() }
    val margin = sales.sumOf { (it.price - it.cost) * it.qty }
    val ranking = sales.groupBy { it.productId }.values.map { group ->
        group.first().label to group.sumOf { it.qty.toLong() }
    }.sortedByDescending { it.second }
}

@Dao
abstract class Ledger {
    @Query("SELECT * FROM Product ORDER BY active DESC, name COLLATE NOCASE")
    abstract fun products(): List<Product>
    @Query("SELECT * FROM Entry ORDER BY day DESC, id DESC")
    abstract fun entries(): List<Entry>
    @Query("SELECT * FROM Product WHERE id=:id")
    abstract fun product(id: Long): Product?
    @Query("SELECT * FROM Entry WHERE id=:id")
    abstract fun entry(id: Long): Entry?
    @Upsert protected abstract fun writeProduct(product: Product)
    @Upsert protected abstract fun writeEntry(entry: Entry)
    @Delete protected abstract fun deleteEntry(entry: Entry)
    @Query("DELETE FROM Product") protected abstract fun clearProducts()
    @Query("DELETE FROM Entry") protected abstract fun clearEntries()

    @Transaction
    open fun snapshot() = Book(products(), entries())

    @Transaction
    open fun save(product: Product) {
        product.validate()
        require(products().none { it.id != product.id && it.name.equals(product.name, true) }) {
            "Nama produk sudah ada"
        }
        writeProduct(product)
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
        require(quantities.isNotEmpty()) { "Pilih produk dahulu" }
        quantities.forEach { (id, count) ->
            val p = requireNotNull(product(id))
            require(p.active && count in 1..MAX_STOCK) { "Periksa produk dan jumlah" }
            val row = Entry(day = day.toString(), type = SALE, label = p.name, price = p.price,
                qty = count, productId = id, cost = p.cost, note = if (recap) "Rekap" else "Kasir")
            row.validate()
            adjust(id, -count)
            writeEntry(row)
        }
    }

    @Transaction
    open fun record(row: Entry) {
        row.validate()
        val old = if (row.id == 0L) null else requireNotNull(entry(row.id))
        if (row.type == SALE) {
            require(old != null && old.copy(day = row.day, qty = row.qty) == row)
            adjust(row.productId, old.qty - row.qty)
        } else require(old == null || old.type == row.type)
        writeEntry(row)
    }

    @Transaction
    open fun remove(id: Long) {
        val row = requireNotNull(entry(id)) { "Catatan sudah dihapus" }
        if (row.type == SALE) adjust(row.productId, row.qty)
        deleteEntry(row)
    }

    @Transaction
    open fun restore(book: Book) {
        val ids = book.products.map { it.id }.toSet()
        require(ids.size == book.products.size && ids.all { it in 1 until Long.MAX_VALUE })
        require(book.entries.distinctBy { it.id }.size == book.entries.size)
        book.products.forEach { it.validate() }
        book.entries.forEach {
            it.validate()
            require(it.id in 1 until Long.MAX_VALUE && (it.type != SALE || it.productId in ids))
        }
        clearEntries()
        clearProducts()
        book.products.forEach { writeProduct(it) }
        book.entries.forEach { writeEntry(it) }
    }
}

@Database(entities = [Product::class, Entry::class], version = 1, exportSchema = false)
abstract class EstehDb : RoomDatabase() {
    abstract fun ledger(): Ledger
}
