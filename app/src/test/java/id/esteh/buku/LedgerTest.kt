package id.esteh.buku

import androidx.room.Room
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LedgerTest {
    private lateinit var db: EstehDb
    private lateinit var dao: Ledger
    private val day = LocalDate.of(2024, 2, 29)
    private val feb = YearMonth.from(day)

    @Before fun init() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), EstehDb::class.java)
            .allowMainThreadQueries().build()
        dao = db.ledger()
        dao.save(Product(name = "Asli", price = 3000, cost = 1000, stock = 10))
        dao.save(Product(name = "Lemon", price = 5000, cost = 2500, stock = 2))
    }
    @After fun close() = db.close()

    @Test fun atomicSaleAndStock() {
        assertThrows(IllegalArgumentException::class.java) {
            dao.sell(day, linkedMapOf(1L to 5, 2L to 3), false)
        }
        assertEquals(10, dao.product(1)!!.stock)
        assertTrue(dao.entries().isEmpty())
        dao.sell(day, mapOf(1L to 2, 2L to 2), false)
        assertEquals(0, dao.product(2)!!.stock)
        assertEquals(16000L, Summary(dao.entries()).net)
    }
    @Test fun correctionsPreserveHistoricalPrice() {
        dao.sell(day, mapOf(1L to 5), true)
        dao.save(dao.product(1)!!.copy(price = 4000, active = false))
        val row = dao.entries().single()
        dao.record(row.copy(qty = 3))
        assertEquals(7, dao.product(1)!!.stock)
        assertEquals(9000L, Summary(dao.entries()).income)
        dao.remove(row.id)
        assertEquals(10, dao.product(1)!!.stock)
    }
    @Test fun monthBoundariesAndCsv() {
        dao.sell(day, mapOf(1L to 2), false)
        dao.record(Entry(day = "2024-02-01", type = EXPENSE, label = "Es, batu", price = 2000, note = "=2+2"))
        dao.record(Entry(day = "2024-03-01", type = INCOME, label = "Maret", price = 5000))
        dao.record(Entry(day = "2024-01-31", type = INCOME, label = "Januari", price = 5000))
        val book = dao.snapshot()
        val csv = book.csv(feb)
        assertEquals(4000L, Summary(book.month(feb)).net)
        assertTrue(csv.contains("\"Es, batu\"") && csv.contains("'=2+2"))
        assertFalse(csv.contains("Maret") || csv.contains("Januari"))
    }
    @Test fun restoreAndRejectInvalidReferences() {
        dao.sell(day, mapOf(2L to 1), false)
        val orig = dao.snapshot()
        dao.remove(orig.entries.single().id)
        dao.restore(parseBackup(orig.backup()))
        assertEquals(orig, dao.snapshot())
        assertThrows(IllegalArgumentException::class.java) { dao.restore(orig.copy(products = emptyList())) }
        assertEquals(orig, dao.snapshot())
    }

    @Test fun catalogMovesKeepPreviousSalesAndStock() {
        dao.moveProducts(setOf(1, 2), 1)
        dao.sell(day, mapOf(1L to 2), false)
        dao.saveCategory(DrinkCategory(name = "Jus", style = 4))
        val juice = dao.snapshot().categories.first { it.name == "Jus" }
        dao.moveProducts(setOf(1, 2), juice.id)
        dao.saveCategory(juice.copy(name = "Buah"))
        val state = dao.snapshot()
        assertEquals("Buah", state.category(dao.product(1)!!.categoryId).name)
        assertEquals("Es Teh", state.entries.single().category)
        assertEquals(8, dao.product(1)!!.stock)
        assertThrows(IllegalArgumentException::class.java) { dao.removeCategory(juice.id) }
        assertThrows(IllegalArgumentException::class.java) { dao.saveCategory(DrinkCategory(name = "buah", style = 0)) }
        dao.moveProducts(setOf(1, 2), OTHER)
        dao.removeCategory(juice.id)
        assertEquals(startingCategories, dao.snapshot().categories)
    }

    @Test fun sameVariantInDifferentCategoriesAndRejectDuplicateMoves() {
        dao.moveProducts(setOf(1), 1)
        dao.save(Product(name = "Asli", price = 7000, cost = 4000, stock = 7, categoryId = 2))
        val orig = dao.snapshot()
        assertThrows(IllegalArgumentException::class.java) { dao.moveProducts(setOf(1, 2), 2) }
        assertEquals(orig, dao.snapshot())
    }

    @Test fun partialCancellationThenTicketNeverCreditsTwice() {
        dao.moveProducts(setOf(1), 1)
        dao.moveProducts(setOf(2), 3)
        dao.sell(day, mapOf(1L to 2, 2L to 2), false)
        val first = dao.entries().first { it.productId == 1L }
        val second = dao.entries().first { it.productId == 2L }
        assertEquals(first.ticket, second.ticket)
        dao.cancel(first.id, false, "Salah rasa")
        assertEquals(10, dao.product(1)!!.stock)
        assertEquals(0, dao.product(2)!!.stock)
        val s = Summary(dao.entries())
        assertEquals(2L, s.cups)
        assertEquals(10000L, s.net)
        assertEquals(5000L, s.margin)
        assertEquals("Pop Ice", s.categorySales.single().name)
        assertThrows(IllegalArgumentException::class.java) { dao.cancel(first.id, true, "") }
        assertThrows(IllegalArgumentException::class.java) { dao.remove(first.id) }
        assertThrows(IllegalArgumentException::class.java) { dao.record(first.copy(qty = 4)) }
        dao.cancel(second.id, true, "Tidak jadi")
        assertEquals(10, dao.product(1)!!.stock)
        assertEquals(2, dao.product(2)!!.stock)
        assertTrue(Summary(dao.entries()).valid.isEmpty())
        val csv = dao.snapshot().csv(feb)
        assertTrue(csv.contains("Dibatalkan") && csv.contains("Salah rasa"))
        assertTrue(csv.contains(",0,3000,1000,0,0,"))
        val state = dao.snapshot()
        dao.restore(parseBackup(state.backup()))
        assertEquals(state, dao.snapshot())
    }

    @Test fun voidWholeOrderAfterEditPreservesSeparateOrder() {
        dao.sell(day, mapOf(1L to 2, 2L to 1), true)
        val row = dao.entries().first { it.productId == 1L }
        dao.record(row.copy(qty = 4))
        dao.sell(day, mapOf(1L to 1), false)
        dao.cancel(row.id, true, "Rekap ganda")
        assertEquals(9, dao.product(1)!!.stock)
        assertEquals(2, dao.product(2)!!.stock)
        assertEquals(3000L, Summary(dao.entries()).net)
        assertEquals(2, dao.entries().count { it.cancelled() })
    }

    @Test fun cancellationFailureRollsBackEntireOrder() {
        dao.sell(day, linkedMapOf(1L to 2, 2L to 1), false)
        dao.save(dao.product(2)!!.copy(stock = MAX_STOCK))
        val before = dao.snapshot()
        assertThrows(IllegalArgumentException::class.java) {
            dao.cancel(before.entries.first().id, true, "")
        }
        assertEquals(before, dao.snapshot())
    }

    @Test fun cancelExpenseAndIncomeWithoutStockChange() {
        dao.record(Entry(day = day.toString(), type = EXPENSE, label = "Es", price = 4000))
        dao.record(Entry(day = day.toString(), type = INCOME, label = "Bonus", price = 9000))
        val before = dao.products()
        dao.entries().forEach { dao.cancel(it.id, true, "Duplikat") }
        assertEquals(before, dao.products())
        assertEquals(0L, Summary(dao.entries()).net)
        assertEquals(2, dao.entries().size)
    }

    @Test fun versionOneBackupDefaultsToOtherAndNoAccidentalGrouping() {
        val legacy = """{"esteh":1,"products":[
          {"id":11,"name":"Leci","price":6000,"cost":3000,"stock":8,"active":true}],
          "entries":[{"id":20,"day":"2024-02-29","type":"Penjualan","label":"Leci",
          "price":6000,"qty":1,"productId":11,"cost":3000,"note":"Kasir"},
          {"id":21,"day":"2024-02-29","type":"Penjualan","label":"Leci",
          "price":6000,"qty":1,"productId":11,"cost":3000,"note":"Kasir"}]}"""
        dao.restore(parseBackup(legacy))
        assertEquals(OTHER, dao.product(11)!!.categoryId)
        assertEquals(12000L, Summary(dao.entries()).income)
        dao.cancel(20, true, "")
        assertEquals(9, dao.product(11)!!.stock)
        assertEquals(6000L, Summary(dao.entries()).income)
    }

    @Test fun upgradeDatabaseInPlacePreservesOldRows() {
        val app = RuntimeEnvironment.getApplication()
        val file = "old-ledger.db"
        app.deleteDatabase(file)
        app.openOrCreateDatabase(file, 0, null).use {
            it.execSQL("CREATE TABLE Product (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, price INTEGER NOT NULL, cost INTEGER NOT NULL, stock INTEGER NOT NULL, active INTEGER NOT NULL)")
            it.execSQL("CREATE TABLE Entry (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, day TEXT NOT NULL, type TEXT NOT NULL, label TEXT NOT NULL, price INTEGER NOT NULL, qty INTEGER NOT NULL, productId INTEGER NOT NULL, cost INTEGER NOT NULL, note TEXT NOT NULL)")
            it.execSQL("INSERT INTO Product VALUES(1, 'Asli', 3000, 1000, 9, 1)")
            it.execSQL("INSERT INTO Entry VALUES(1, '2024-02-29', 'Penjualan', 'Asli', 3000, 1, 1, 1000, 'Kasir')")
            it.version = 1
        }
        val migrated = Room.databaseBuilder(app, EstehDb::class.java, file).addMigrations(MIGRATION_1_2)
            .allowMainThreadQueries().build()
        try {
            val data = migrated.ledger().snapshot()
            assertEquals(9, data.products.single().stock)
            assertEquals(OTHER_NAME, data.entries.single().category)
            assertEquals(3000L, Summary(data.entries).net)
        } finally {
            migrated.close()
            app.deleteDatabase(file)
        }
    }
}
