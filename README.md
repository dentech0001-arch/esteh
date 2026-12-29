# Esteh 2

Kasir dan pembukuan minuman untuk satu HP Android 8.0 atau lebih baru. Produk, kategori, stok dan transaksi disimpan di HP. Aplikasi tidak meminta izin internet.

[**Unduh Esteh 2 untuk Android**](https://github.com/dentech0001-arch/esteh/releases/download/v2.0.0-uji/Esteh-2.apk) · [Halaman versi uji](https://github.com/dentech0001-arch/esteh/releases/tag/v2.0.0-uji)

Buka tautan dari HP, ketuk berkas APK, lalu pilih **Instal**. Jika perlu, buka halaman versi uji dan pilih **Assets → Esteh-2.apk**. Tidak perlu login GitHub atau mengekstrak ZIP.

## Tampilan dengan data contoh

<img alt="beranda" src="docs/beranda.png" width="30%" /> <img alt="kasir" src="docs/kasir.png" width="30%" /> <img alt="konfirmasi" src="docs/konfirmasi.png" width="30%" />

## Pindah dari versi 1

Versi uji sebelumnya memakai kunci penandatanganan sementara. Esteh 2 memiliki ID aplikasi sendiri sehingga bisa dipasang berdampingan dengan Esteh lama. Kedua aplikasi menyimpan data terpisah.

1. Di **Esteh lama**, buka **Beranda → ikon folder → Buat cadangan**. Simpan berkas JSON di folder Unduhan HP.
2. Di **Esteh 2**, pilih **Pulihkan cadangan dari Esteh lama → Pulihkan dari berkas**. Pilih JSON tadi, periksa jumlah catatan dan konfirmasi. Pemulihan mengganti isi Esteh 2. Lakukan sebelum memasukkan data baru.
3. Cek jumlah produk, stok dan laporan. Jangan hapus aplikasi lama sampai semua data sesuai. Gunakan satu aplikasi untuk transaksi berikutnya agar pembukuan tidak terpisah.
4. Produk lama masuk ke **Lainnya**. Buka **Produk → Pindah kategori**, pilih beberapa varian sekaligus, lalu pilih tujuannya. Riwayat lama tetap memakai kategori Lainnya karena versi 1 tidak merekam kategori atau nomor pesanan.

## Cara pakai

| Menu | Panduan |
| --- | --- |
| Produk → Kategori | Pilih Es Teh, Kopi, Pop Ice atau Lainnya. Tambah kategori, ubah nama dan pilih gambar minuman. Kategori yang sudah kosong bisa dihapus, kecuali Lainnya. |
| Produk → Tambah produk | Pilih kategori, lalu isi nama varian, harga jual, modal dan stok. Nama varian boleh sama di dua kategori berbeda. |
| Produk → + Stok | Tambah persediaan. Untuk mengganti jumlah atau menonaktifkan produk, ketuk kartu produk. Stok dihitung per varian dalam gelas siap jual. |
| Kasir | Cari varian, gunakan tombol tambah dan kurang atau ketuk kartu untuk mengetik jumlah. Pesanan bisa mencampur kategori. Cek jumlah sebelum menekan Simpan. |
| Rekap harian | Pilih tanggal. Jika 12 gelas sudah tercatat dari total 30, masukkan **18**. Rekap menambah jumlah terjual dan mengurangi stok yang tersedia sekarang. |
| Kas | Penjualan masuk otomatis. Pilih tanggal untuk mencatat pemasukan lain atau pengeluaran. |
| Laporan | Pilih bulan untuk melihat penjualan per kategori, varian dan margin. Ekspor CSV mencakup tanggal 1 sampai hari terakhir bulan yang dipilih. |

## Pembatalan

- **Belum disimpan** — tekan ikon tempat sampah di samping total keranjang, lalu **Kosongkan**. Kas dan stok belum berubah.
- **Sudah disimpan** — buka riwayat di **Kas** atau **Laporan**. Ketuk baris transaksi dan pilih **Batalkan transaksi**. Untuk pesanan dengan beberapa item aktif, pilih **Item ini** atau **Satu pesanan**. Isi alasan jika perlu dan cek dampaknya sebelum menekan **Ya, batalkan**. Pesanan lama dari versi 1 hanya bisa dibatalkan per baris.
- **Setelah dibatalkan** — penjualan mengembalikan stok item terkait sekali saja. Catatan batal tetap bisa dilihat dengan filter **Dibatalkan** dan tidak bisa diedit lagi. Kas, margin, grafik dan rekap mengoreksi periode transaksi asal. Fitur ini hanya mengubah pembukuan di HP.
- **Salah jumlah** — pilih **Edit catatan** untuk mengoreksi jumlah. Stok disesuaikan berdasarkan selisih. Menghapus catatan menghilangkan baris secara permanen, sedangkan pembatalan mempertahankan jejak transaksi.

## Membaca laporan dan menjaga data

- **Selisih kas** = penjualan + pemasukan lain − pengeluaran yang dicatat. Menambah stok tidak otomatis mencatat belanja.
- **Margin kotor** = jumlah terjual × (harga jual − modal per gelas) untuk setiap baris penjualan aktif, lalu dijumlahkan. Modal kosong dianggap nol. Perubahan harga, modal atau kategori berikutnya tidak mengubah riwayat.
- **CSV** memakai UTF-8 dengan pemisah koma dan nominal rupiah bulat. Setiap varian terjual punya baris sendiri. Baris batal memakai jumlah, pemasukan dan pengeluaran nol, disertai status, waktu dan alasan pembatalan.
- **Cadangan JSON** menyimpan seluruh kategori, produk, stok dan transaksi. Simpan secara pribadi karena berkas tidak dienkripsi. Buat cadangan di luar folder aplikasi sebelum mengganti HP atau versi uji. CSV tidak bisa dipakai untuk memulihkan stok.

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
