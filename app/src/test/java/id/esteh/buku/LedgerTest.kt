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
}
