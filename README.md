# Esteh

Aplikasi kasir dan pembukuan es teh untuk satu HP Android 8.0 atau lebih baru. Kotlin, Jetpack Compose dan Room. Aplikasi tidak meminta izin internet. Produk, stok dan transaksi disimpan di HP. Repo ini hanya untuk kode aplikasi.

## Pasang dari HP

1. Masuk ke GitHub melalui browser HP. Buka [Esteh APK](https://github.com/dentech0001-arch/esteh/actions/workflows/android.yml).
2. Pilih proses terbaru dengan tanda centang hijau. Jika perlu membuat ulang, tekan **Run workflow**, pilih **main**, lalu **Run workflow**.
3. Di bagian **Artifacts**, unduh **Esteh-Android** dan ekstrak ZIP di aplikasi File.
4. Buka APK di dalamnya. Periksa asal berkas sebelum mengizinkan pemasangan. Gunakan penyimpanan perangkat untuk menyimpan ekspor saat offline.

**Sebelum update**, buat cadangan di Beranda melalui ikon folder. Jika konfigurasi kunci rilis belum tersedia, hasilnya adalah `Esteh-Uji.apk` dengan kunci sementara. Versi uji berbeda bisa memerlukan instalasi ulang yang menghapus data aplikasi. Pastikan cadangan tersimpan di luar folder data aplikasi sebelum mencopot versi lama.

## Mulai berjualan

| Menu | Cara pakai |
| --- | --- |
| Produk | Tambah nama, harga jual, modal per gelas dan stok awal. Tambah stok untuk barang masuk. Gunakan ikon pensil untuk koreksi jumlah atau menonaktifkan produk. |
| Kasir | Atur jumlah dengan tombol atau ketik langsung, cek total, lalu simpan. Satu pesanan bisa memuat beberapa produk. Setiap produk tampil sebagai satu baris riwayat. |
| Rekap harian | Pilih tanggal di menu Kasir. Jika 12 gelas sudah tercatat dari total 30, masukkan **18**. Rekap menambah jumlah terjual dan mengurangi stok yang tersedia sekarang. |
| Kas | Pilih tanggal lalu catat pengeluaran dan pemasukan lain. Penjualan masuk otomatis. Ketuk catatan untuk mengubah atau menghapusnya. |
| Laporan | Pilih bulan dengan panah. Ekspor CSV mencakup tanggal 1 hingga akhir bulan tersebut, termasuk tahun kabisat. |

Stok dihitung per produk dalam gelas siap jual. Tanda stok rendah muncul saat tersisa lima gelas atau kurang. Bila satu produk tidak cukup, seluruh penjualan dibatalkan. Koreksi dan penghapusan penjualan menyesuaikan stok. Perubahan harga, modal atau nama produk tidak mengubah riwayat.

## Cara membaca angka

- **Selisih kas** = penjualan + pemasukan lain − pengeluaran yang dicatat. Menambah stok tidak otomatis mencatat belanja.
- **Margin kotor** = jumlah terjual × (harga jual − modal per gelas) untuk setiap baris penjualan, lalu dijumlahkan. Modal kosong dianggap nol. Hindari mengurangi biaya bahan yang sama dua kali.
- **CSV** memakai UTF-8 dan pemisah koma. Nominal berupa rupiah bulat. Kolom pemasukan dan pengeluaran terpisah.
- **Cadangan JSON** menyimpan seluruh produk serta transaksi. Buka ikon folder di Beranda untuk membuat atau memulihkan cadangan. Pemulihan mengganti data setelah konfirmasi. Berkas tidak dienkripsi. Simpan secara pribadi dan buat salinan di perangkat lain untuk mengantisipasi HP hilang. CSV tidak dapat dipakai untuk memulihkan stok.

## Pengembangan

GitHub Actions memakai JDK 17, Gradle 8.10.2 dan SDK 35. Di lingkungan yang sudah memasang ketiganya, jalankan `gradle assembleDebug testDebugUnitTest`. Pengujian memakai Room in-memory dengan Robolectric.

Untuk APK rilis yang bisa diperbarui, pemilik repo perlu menyimpan kunci penandatanganan tetap secara pribadi. Atur empat **Actions secrets** di pengaturan repo.

| Nama | Isi |
| --- | --- |
| `ESTEH_KEYSTORE_BASE64` | Keystore JKS dalam Base64 |
| `ESTEH_STORE_PASSWORD` | Kata sandi keystore |
| `ESTEH_KEY_ALIAS` | Alias kunci |
| `ESTEH_KEY_PASSWORD` | Kata sandi kunci |

Jangan unggah kunci, kata sandi, cadangan atau data usaha ke repo publik. Setelah konfigurasi lengkap, jalankan lagi workflow untuk menghasilkan `Esteh.apk`. Gunakan kunci yang sama untuk seluruh rilis berikutnya.
