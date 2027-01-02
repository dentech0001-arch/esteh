# Koen Tji Tea

Kasir dan pembukuan minuman untuk Android 8.0 atau lebih baru. Stok, foto, kategori, dan catatan disimpan di HP. Aplikasi bisa digunakan tanpa internet.

[**Unduh Koen-Tji-Tea.apk**](https://github.com/dentech0001-arch/esteh/releases/download/v2.1.0-uji/Koen-Tji-Tea.apk) · [Rilis 2.1.0 untuk Android](https://github.com/dentech0001-arch/esteh/releases/tag/v2.1.0-uji)

Buka tautan dari HP, ketuk berkas APK, lalu pilih **Instal**. Di halaman rilis, pilih **Assets → Koen-Tji-Tea.apk**.

## Pindah dari Esteh atau Esteh 2

Versi uji menggunakan kunci sementara. Koen Tji Tea versi uji dipasang berdampingan dengan Esteh 2. Data masing-masing aplikasi terpisah.

1. Di aplikasi lama, buka **Beranda → ikon folder → Buat cadangan**. Simpan berkas JSON di folder Unduhan.
2. Di **Koen Tji Tea**, buka **Beranda → ikon folder → Pulihkan dari berkas**. Pilih JSON tadi, cek jumlah catatan, lalu konfirmasi. **Pemulihan mengganti seluruh data di aplikasi tujuan.** Lakukan sebelum mencatat transaksi baru.
3. Cocokkan stok, transaksi, dan saldo sebelum menghapus aplikasi lama. Setelah cocok, lanjutkan transaksi di satu aplikasi saja.
4. Kategori dari Esteh 2 tetap sama. Produk versi 1 masuk ke **Lainnya**. Gunakan **Produk → Pindah kategori** untuk memindahkan beberapa varian sekaligus.

## Tampilan dengan data contoh

<img alt="Beranda Koen Tji Tea" src="docs/beranda.png" width="30%" /> <img alt="Tampilan kisi produk" src="docs/kisi.png" width="30%" /> <img alt="Koreksi transaksi kemarin" src="docs/kemarin.png" width="30%" />
<img alt="Edit produk" src="docs/edit-produk.png" width="30%" /> <img alt="Kasir" src="docs/kasir.png" width="30%" /> <img alt="Edit penjualan" src="docs/edit-penjualan.png" width="30%" />

## Mengatur produk

- Di **Produk → Tambah produk**, pilih kategori dan isi nama, harga jual, modal per gelas, dan stok. Nama varian boleh sama di kategori berbeda.
- Pilih foto dari galeri atau gunakan gambar bawaan kategori. Salinan kecil foto disimpan di HP dan ikut dicadangkan. Ketuk produk untuk mengganti atau menghapus fotonya.
- Gunakan ikon kisi atau daftar untuk mengubah tampilan katalog. Aplikasi mengingat pilihan ini. Matikan **Tampil di kasir** untuk menyembunyikan produk sementara.
- Ketuk **+ Stok** untuk menambah stok. Mengubah angka stok lewat formulir produk akan mengganti jumlah yang tersedia.
- **Hapus produk** meminta konfirmasi. Produk tanpa riwayat dihapus permanen. Produk dengan riwayat masuk ke **Arsip** agar transaksi lama tetap bisa dikoreksi. Buka **Produk → Arsip → Pulihkan** untuk mengembalikannya.

## Mengoreksi pembukuan

1. Buka **Kas → Kemarin**. Gunakan panah atau kalender untuk memilih tanggal lain.
2. Ketuk ikon pensil di samping catatan aktif. Untuk penjualan, sesuaikan produk, jumlah, harga, modal, tanggal, atau catatan. Untuk transaksi kas, ubah jenis pemasukan atau pengeluaran, kategori, nominal, tanggal, atau catatan.
3. Cek total dan perubahan stok, lalu ketuk **Simpan**. Koreksi mengganti baris lama. Perubahan harga dan modal di sini hanya berlaku untuk transaksi tersebut. Jika tanggal berganti bulan, laporan dan CSV mengikuti tanggal baru.
4. Untuk transaksi yang belum tercatat, pilih **+ Penjualan**, **+ Pemasukan**, atau **+ Pengeluaran** pada tanggal yang dituju. Tambah penjualan menggunakan harga dan modal saat ini sebagai nilai awal. Periksa angkanya untuk transaksi lama.

Penjualan mengurangi stok yang tersedia sekarang. Jika jumlah dikurangi, selisihnya dikembalikan. Jika produk diganti, stok produk lama dikembalikan dan stok produk pengganti dikurangi dalam satu transaksi. Perubahan ditolak jika stok kurang.

## Kasir dan pembatalan

- **Kasir** mendukung beberapa kategori dalam satu pesanan. Tekan tombol tambah atau kurang, atau ketuk kartu untuk mengetik jumlah. Ikon tempat sampah mengosongkan keranjang yang belum disimpan.
- **Kasir → Rekap harian** menambahkan penjualan pada tanggal yang dipilih. Jika 12 gelas sudah tercatat dari total 30, masukkan 18 gelas.
- Untuk membatalkan transaksi tersimpan, ketuk baris di **Kas** atau **Laporan**, lalu pilih **Batalkan transaksi**. Pilih **Item ini** atau **Satu pesanan** bila tersedia. Cek dampaknya dan ketuk **Ya, batalkan**.
- Pembatalan mengembalikan stok sekali saja. Catatan batal tetap ada di filter **Dibatalkan** dan terkunci dari pengeditan. **Hapus catatan** menghilangkan baris aktif secara permanen.

## Laporan dan cadangan

- **Selisih kas** = penjualan + pemasukan lain − pengeluaran yang dicatat. Menambah stok tidak otomatis mencatat belanja.
- **Margin kotor** dihitung dari jumlah terjual × (harga jual − modal per gelas) untuk setiap penjualan aktif. Modal kosong dihitung nol.
- **Laporan → Ekspor CSV** mencakup satu bulan yang dipilih. Format UTF-8, pemisah koma, dan nominal rupiah bulat. Baris batal memiliki jumlah, pemasukan, dan pengeluaran nol beserta waktu dan alasan pembatalan. Ekspor ulang jika ada koreksi setelah berkas dibuat.
- **Cadangan JSON** menyimpan kategori, produk, foto, arsip, stok, dan transaksi. Simpan secara pribadi karena berkas tidak dienkripsi. CSV tidak bisa dipakai untuk memulihkan data.

## Pengembangan

GitHub Actions memakai JDK 17, Gradle 8.10.2 dan SDK 35. Di lingkungan yang sudah memasang ketiganya, jalankan `gradle assembleDebug testDebugUnitTest`. Pengujian memakai Room dan Robolectric. Kode mempertahankan ID paket produksi dan nama database lama. Varian uji memakai akhiran `.koentji`.

Untuk rilis dengan kunci tetap, atur empat **Actions secrets** di pengaturan repo.

| Nama | Isi |
| --- | --- |
| `ESTEH_KEYSTORE_BASE64` | Keystore JKS dalam Base64 |
| `ESTEH_STORE_PASSWORD` | Kata sandi keystore |
| `ESTEH_KEY_ALIAS` | Alias kunci |
| `ESTEH_KEY_PASSWORD` | Kata sandi kunci |

Jangan unggah kunci, kata sandi, cadangan atau data usaha ke repo publik. Gunakan kunci yang sama untuk seluruh rilis produksi berikutnya.
