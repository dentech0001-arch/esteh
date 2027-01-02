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
import org.junit.Before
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

    // Robolectric can retain SQLite state between activities, including AUTOINCREMENT ids.
    @Before fun emptyCatalogAndLedger() {
        val vm = ViewModelProvider(ui.activity)[ShopModel::class.java]
        awaitDatabase(vm)
        ui.runOnIdle {
            if (vm.grid) vm.toggleGrid()
            vm.runTask { restore(Book()) }
        }
        awaitDatabase(vm)
        assertEquals(Book(), vm.book)
    }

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
                val ids = products().associate { it.name to it.id }
                (0..6).forEach { i ->
                    sell(today.minusDays(i.toLong()), mapOf(ids.getValue("Teh Original") to (2 + (i*3)%7)), false)
                }
                sell(today, mapOf(ids.getValue("Kopi Susu") to 3), false)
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
        ui.onNodeWithContentDescription("Tampilan kisi").performClick()
        capture("kisi")
        ui.onNodeWithContentDescription("Tampilan daftar").performClick()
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

    @Test fun editYesterdayFromCashAndPreserveTodaysFigures() {
        val vm = ViewModelProvider(ui.activity)[ShopModel::class.java]
        awaitDatabase(vm)
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        ui.runOnIdle {
            vm.runTask {
                save(Product(name = "Melati", price = 5000, cost = 1500, stock = 20, categoryId = 1))
                sell(yesterday, mapOf(products().single().id to 4), false)
                record(Entry(day = today.toString(), type = EXPENSE, label = "Gula", price = 2000))
            }
        }
        awaitDatabase(vm)
        ui.onNodeWithText("Koen Tji Tea").assertIsDisplayed()
        ui.onNodeWithText("Kas").performClick()
        ui.onNodeWithText("Kemarin").performClick()
        capture("kemarin")
        ui.onNodeWithContentDescription("Edit Melati").performClick()
        capture("edit-penjualan")
        ui.onAllNodes(hasSetTextAction())[0].performTextReplacement("3")
        ui.onAllNodes(hasSetTextAction())[1].performTextReplacement("4000")
        ui.onNodeWithText("Simpan").performClick()
        awaitDatabase(vm)
        assertEquals(17, vm.book.products.single().stock)
        assertEquals(12000L, Summary(vm.book.daily(yesterday)).net)
        assertEquals(-2000L, Summary(vm.book.daily(today)).net)
        ui.onNodeWithText("Hari ini").performClick()
        ui.onNodeWithContentDescription("Edit Gula").performClick()
        ui.onAllNodes(hasSetTextAction())[1].performTextReplacement("3500")
        ui.onNodeWithText("Simpan").performClick()
        awaitDatabase(vm)
        assertEquals(-3500L, Summary(vm.book.daily(today)).net)
    }

    @Test fun manageProductAndChangeDisplay() {
        val vm = ViewModelProvider(ui.activity)[ShopModel::class.java]
        awaitDatabase(vm)
        ui.onNodeWithText("Produk").performClick()
        ui.onNodeWithText("Tambah produk").performClick()
        ui.onAllNodes(hasSetTextAction())[0].performTextInput("Madu")
        ui.onAllNodes(hasSetTextAction())[1].performTextInput("6000")
        ui.onAllNodes(hasSetTextAction())[3].performTextInput("25")
        ui.onNodeWithText("Simpan").performClick()
        awaitDatabase(vm)
        assertEquals("Madu", vm.book.products.single().name)
        ui.onNodeWithContentDescription("Tampilan kisi").performClick()
        ui.onNodeWithContentDescription("Ubah Madu").performClick()
        capture("edit-produk")
        ui.onAllNodes(hasSetTextAction())[0].performTextReplacement("Madu Lemon")
        ui.onNodeWithText("Simpan").performClick()
        awaitDatabase(vm)
        ui.onNodeWithContentDescription("Ubah Madu Lemon").performClick()
        ui.onNodeWithText("Hapus produk").performScrollTo().performClick()
        ui.onNodeWithText("Hapus").performClick()
        awaitDatabase(vm)
        assertEquals(0, vm.book.products.size)
    }

    @Test fun productPhotoSurvivesWithoutOriginalImage() {
        val vm = ViewModelProvider(ui.activity)[ShopModel::class.java]
        awaitDatabase(vm)
        val file = File(ui.activity.cacheDir, "photo.jpg")
        val image = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
        file.outputStream().use { check(image.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
        image.recycle()
        val photo = importPhoto(ui.activity.contentResolver, android.net.Uri.fromFile(file))
        file.delete()
        ui.runOnIdle {
            vm.runTask {
                save(Product(name = "Foto", price = 3000, cost = 500, stock = 8, photo = photo))
                restore(parseBackup(snapshot().backup()))
            }
        }
        awaitDatabase(vm)
        assertEquals(photo, vm.book.products.single().photo)
    }
}
