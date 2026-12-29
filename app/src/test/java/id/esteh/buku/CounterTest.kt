package id.esteh.buku

import android.graphics.Bitmap
import android.os.Looper
import org.robolectric.Shadows.shadowOf
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w393dp-h851dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CounterTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    // Robolectric pauses Android's main looper while IO workers post Room results.
    private fun awaitDatabase(vm: ShopModel) {
        ui.waitUntil(15000) {
            shadowOf(Looper.getMainLooper()).idle()
            !vm.busy
        }
        ui.waitForIdle()
    }

    private fun capture(name: String) {
        ui.waitForIdle()
        val dir = File("build/preview").apply { mkdirs() }
        val bitmap = ui.runOnIdle {
            val root = ui.activity.window.decorView
            Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also {
                root.draw(Canvas(it))
            }
        }
        File(dir, "$name.png").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        bitmap.recycle()
    }

    @Test fun checkoutAcrossCategoriesAndCancelFromHistory() {
        val vm = ViewModelProvider(ui.activity)[ShopModel::class.java]
        awaitDatabase(vm)
        val today = LocalDate.now()
        ui.runOnIdle {
            vm.runTask {
                save(Product(name = "Teh Original", price = 3000, cost = 900, stock = 70, categoryId = 1))
                save(Product(name = "Kopi Susu", price = 8000, cost = 3500, stock = 25, categoryId = 2))
                save(Product(name = "Stroberi", price = 6000, cost = 2500, stock = 14, categoryId = 3))
                save(Product(name = "Taro", price = 6000, cost = 2200, stock = 5))
                (0..6).forEach { i ->
                    sell(today.minusDays(i.toLong()), mapOf(1L to (2 + (i*3)%7)), false)
                }
                sell(today, mapOf(2L to 3), false)
                record(Entry(day = today.toString(), type = EXPENSE, label = "Gula", price = 10000))
            }
        }
        awaitDatabase(vm)
        assertEquals(4, vm.book.products.size)
        val before = vm.book
        val income = Summary(before.entries).income
        capture("beranda")
        ui.onNodeWithText("Produk").performClick()
        capture("produk")
        ui.onNodeWithText("Kasir").performClick()
        capture("kasir")
        ui.onAllNodesWithText("Es Teh")[0].performClick()
        ui.onNodeWithContentDescription("Tambah Teh Original").performClick()
        ui.onAllNodesWithText("Kopi")[0].performClick()
        ui.onNodeWithContentDescription("Tambah Kopi Susu").performClick()
        ui.onNodeWithText("Cek · 2 gelas").performClick()
        ui.onNodeWithText("Simpan").performClick()
        awaitDatabase(vm)
        assertEquals(income + 11000, Summary(vm.book.entries).income)
        ui.onNodeWithText("Kas").performClick()
        capture("kas")
        ui.onAllNodesWithText("Teh Original")[0].performClick()
        ui.onNodeWithText("Batalkan transaksi").performClick()
        ui.onNodeWithText("Satu pesanan").performClick()
        ui.onNodeWithText("Salah input").performClick()
        capture("konfirmasi")
        ui.onNodeWithText("Ya, batalkan").performClick()
        awaitDatabase(vm)
        assertEquals(before.products, vm.book.products)
        assertEquals(income, Summary(vm.book.entries).income)
        assertEquals(2, vm.book.entries.count { it.cancelled() })
        assertEquals(2, vm.book.entries.count { it.reason == "Salah input" })
        capture("pembatalan")
        ui.onNodeWithText("Laporan").performClick()
        capture("laporan")
    }
}
