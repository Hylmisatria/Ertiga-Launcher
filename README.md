# Ertiga Launcher (GX - 2015 SFT)

Launcher head unit Android untuk **Suzuki Ertiga GX - 2015 SFT** dengan mobil 3D silver (`ertiga.glb`) yang bergerak mengikuti GPS, jam & waktu salat dinamis sesuai lokasi GPS, widget **Radio** head unit, cuaca Open-Meteo, kontrol musik yang sedang diputar, volume, Bluetooth, dan pintasan aplikasi yang dapat diatur langsung di head unit.

Minimal **Android 8.0** (`minSdk 26`).

## Cara mendapatkan APK (GitHub Actions)

1. Setiap push ke cabang `main` (atau jalankan manual lewat tab **Actions** -> **Buat APK**) akan otomatis menjalankan `python3 tools/build_www.py` dan membangun `ErtigaLauncher.apk`.
2. Buka **Releases**: semua versi (`v1.0.1`, `v1.0.2`, dst.) tersimpan permanen, dan versi terbaru ditandai **Latest**. Unduh file `ErtigaLauncher-v1.0.x.apk` dari head unit atau HP.
3. Pasang APK, tekan **Home**, lalu pilih **Ertiga Launcher** -> *Selalu*.

### Agar pembaruan APK bisa menimpa versi lama (tanpa uninstall)
Tambahkan dua *Secrets* di **Settings -> Secrets and variables -> Actions**:
- `KEYSTORE_B64`: isi file `.jks` release keystore (alias `ertiga`) yang di-encode ke Base64.
- `KEYSTORE_PASSWORD`: kata sandi keystore tersebut.

Tanpa kedua secret ini, APK tetap berhasil dibuat memakai kunci debug sementara (pembaruan harus hapus lalu pasang ulang).

## Kustomisasi langsung di head unit

- **Widget Radio**: ketuk **Pilih app** di kartu Radio untuk memilih aplikasi Radio/FM bawaan head unit atau memasukkan nama paket Android secara manual. Saat pertama dijalankan di head unit, launcher otomatis mendeteksi aplikasi yang mengandung kata `radio` atau `fm`.
- **Dock & Semua aplikasi**: bawaan dock berisi **YouTube**, **Spotify**, **CarPlay**, **Android Auto**, **Radio**, dan **Equalizer**. Tekan lama ikon (atau buka **Semua aplikasi** -> **Atur**) untuk mengganti aplikasi tujuan dari daftar aplikasi terpasang, ubah nama/ikon/warna, pin/unpin dari dock, atau menggeser urutan ikon.
- **Equalizer / DSP**: ketuk ikon Equalizer untuk membuka panel equalizer sistem (atau pilih aplikasi DSP khusus lewat editor pintasan).
- **Musik (Now Playing)**: ketuk **Izinkan** pada kartu Musik dan aktifkan *Ertiga Launcher* di *Akses notifikasi*.
- **Jam & Nama Mobil**: tekan lama jam untuk mengatur ukuran, format 12/24 jam, dan tanggal; tekan lama tulisan `ERTIGA` untuk mengubah nama, subjudul, dan teks plat nomor 3D.
- **Tema Otomatis Ikut Lampu Utama**: di menu **Tema tampilan**, mode default memantau status *night mode* sistem Android dan penurunan kecerahan layar saat kabel lampu utama (`ILL`) head unit aktif, lengkap dengan slider ambang redup dan tombol kalibrasi 1 ketuk.
- **Waktu Salat**: otomatis menghitung jadwal kriteria Kemenag RI sesuai lokasi GPS terkini (perhitungan lokal saat offline + pembaruan API Aladhan saat online).
- **Mode Simulasi (Browser/PC)**: klik tombol **Simulasi** di bar atas atau di **Pengaturan** untuk menguji animasi mobil 3D, jalan bergerak, lampu rem, trip, dan peringatan batas kecepatan tanpa GPS asli.

## Struktur proyek

- `web/launcher.html` : sumber antarmuka launcher (HTML/CSS/JS).
- `web/ertiga.glb` : model 3D Suzuki Ertiga silver.
- `tools/build_www.py` : membundel `web/launcher.html`, pustaka lokal (`lib/`), dan `web/ertiga.glb` menjadi `app/src/main/assets/www/index.html`.
- `app/src/main/java/id/sft/ertiga/` : wrapper Android WebView (`MainActivity.java`, `Bridge.java`, `MediaListener.java`).

## Lisensi data & kredit

Berdasarkan desain dasar Ertiga Launcher (`cilacapmalang1/Ertiga-Launcher`) yang disesuaikan untuk **GX - 2015 SFT**.
Cuaca © Open-Meteo · nama kota/wilayah Nominatim/OSM · jadwal salat kriteria Kemenag RI (perhitungan lokal + API Aladhan).
