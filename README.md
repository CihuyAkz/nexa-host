
<p align="center">
  <img src="assets/20261202_133637.png" width="100%" alt="NEXA MCSERVERHOST">
</p>

# NexaHost Android

**Kelola dan jalankan Minecraft Java Server dari Android — secara lokal atau melalui SSH ke perangkat host lain.**


NexaHost adalah aplikasi Android native untuk membuat, mengatur, dan menjalankan **Minecraft Java Server**. Aplikasi ini menyediakan dashboard server, pengelolaan Java runtime, console interaktif, file manager, serta pilihan untuk menjalankan server pada perangkat Android itu sendiri atau pada host lain melalui koneksi SSH.

> **Status proyek:** source code versi `0.1.0`. Fitur yang dijelaskan di bawah sudah memiliki implementasi di source, tetapi build Gradle penuh dan pengujian di perangkat Android maupun host SSH belum dikonfirmasi. Jangan anggap proyek ini sebagai rilis APK yang sudah tervalidasi.

## Daftar Isi

- [Gambaran Proyek](#gambaran-proyek)
- [Fitur](#fitur)
- [Mode Hosting](#mode-hosting)
- [Software Server yang Didukung](#software-server-yang-didukung)
- [Teknologi](#teknologi)
- [Persyaratan](#persyaratan)
- [Build dari Source](#build-dari-source)
- [Cara Memulai](#cara-memulai)
- [Struktur Proyek](#struktur-proyek)
- [Batasan Saat Ini](#batasan-saat-ini)
- [Kredit](#kredit)

## Gambaran Proyek

NexaHost dibuat sebagai panel manajemen server Minecraft Java yang berjalan langsung di Android. Fokus utamanya adalah memberikan alur pengelolaan server dari satu aplikasi: membuat profil, menyiapkan runtime, memilih software server, mengatur resource, menjalankan proses, lalu memantau output melalui console.

Selain hosting lokal, NexaHost memiliki fitur **Host Devices**. Fitur ini memungkinkan aplikasi terhubung ke mesin Linux atau perangkat lain yang menyediakan SSH, mengirim file server JAR, lalu menjalankan proses Java pada mesin tersebut.

Antarmuka menggunakan tema gelap dengan aksen biru/cyan. Navigasi utama terdiri dari Home, Dashboard, dan About. Efek visual *Liquid Glass-inspired* digunakan khusus pada bottom navigation, sedangkan kontrol lainnya memakai komponen native Jetpack Compose/Material.

## Fitur

### Dashboard dan profil server

- Membuat dan mengelola beberapa profil server Minecraft.
- Menentukan nama server, versi Minecraft, loader, port, dan jumlah maksimum pemain.
- Memilih profil resource **Eco**, **Balanced**, **Performance**, atau **Custom**.
- Mengatur Java heap minimum dan maksimum (`Xms` / `Xmx`) serta petunjuk jumlah processor untuk JVM.
- Menambahkan ikon server; gambar ikon diproses menjadi PNG berukuran 64 × 64.
- Pin/unpin server yang ingin ditampilkan di halaman Home.
- Persetujuan Minecraft EULA diperiksa kembali sebelum server dijalankan.

### Java Runtime Manager

- Mengimpor paket Java runtime dari file ZIP.
- Mengekstrak runtime ke penyimpanan privat aplikasi dengan pemeriksaan path dan batas ukuran arsip.
- Mendeteksi executable `bin/java` dan menjalankan pemeriksaan awal `java -version`.
- Menyimpan informasi runtime yang telah diimpor.

Runtime harus dibuat untuk Android dan ABI perangkat yang digunakan. JDK desktop Linux biasa tidak otomatis kompatibel dengan Android.

### Server File Manager

File Manager mengelola direktori kerja server lokal aplikasi:

`filesDir/server-data/<server-id>/`

Operasi yang tersedia di source:

- Menjelajahi folder dan kembali ke root server.
- Mengunggah file dari Android document picker.
- Membaca dan mengedit file teks seperti `.properties`, `.yml`, `.yaml`, `.json`, `.conf`, `.cfg`, `.log`, `.md`, `.toml`, `.xml`, `.sh`, dan `.csv`.
- Mengekspor file melalui Android document picker.
- Membuat file dan folder, mengganti nama, serta menghapus item.
- Pemeriksaan canonical path untuk membatasi operasi di dalam direktori server.
- Menonaktifkan operasi tulis saat server terkait sedang berjalan.

Batas ukuran unggahan adalah 1.5 GB, sedangkan editor teks dibatasi hingga 1 MB.

### Live Server Console

- Melihat output proses server secara langsung.
- Mengirim perintah satu baris ke stdin proses Java yang berjalan.
- Auto-scroll ke output terbaru dan timestamp pada baris output baru.
- Penekanan visual untuk pesan warning dan error.
- Menyalin buffer console yang sedang ditampilkan.
- Mengekspor log lengkap melalui Android document picker.
- Menghapus tampilan buffer tanpa menghapus file log tersimpan.
- Mengirim perintah stop melalui alur penghentian server.

Buffer tampilan dibatasi pada 350 baris terakhir. Log lengkap disimpan di `logs/nexahost-console.log` dalam direktori server.

### Host Devices melalui SSH

NexaHost dapat menggunakan dua jenis host:

- **This device (Local):** menjalankan server pada perangkat Android yang sedang digunakan.
- **Remote host:** menjalankan server pada mesin lain yang bisa diakses melalui SSH.

Untuk remote host, source menyediakan:

- Menambahkan host menggunakan alamat host/IP, port SSH, dan username.
- Autentikasi menggunakan password atau private key.
- Verifikasi dan penyimpanan fingerprint host key sebelum koneksi dipercaya.
- Penyimpanan password, private key, dan passphrase menggunakan enkripsi AES-GCM dengan key dari Android Keystore.
- Mengunggah server JAR dari perangkat Android ke host remote.
- Menjalankan Java secara detached di host remote, mengirim command, serta membaca console log melalui SSH.
- Mencoba tersambung kembali ke proses remote yang sudah berjalan saat tombol Start digunakan lagi.

Host remote harus sudah menyediakan SSH server dan Java yang dapat dijalankan melalui perintah yang dikonfigurasi. Koneksi SSH hanya menangani pengelolaan proses; pengaturan firewall, port forwarding, dan akses jaringan untuk pemain tetap menjadi tanggung jawab host.

### Pengelolaan proses

- Menjalankan proses lokal melalui `ProcessBuilder` dan foreground service Android.
- Menggabungkan standard output dan error output ke console.
- Mengirim perintah ke proses server dan mencoba graceful stop sebelum force-stop.
- Memeriksa konfigurasi heap, kebutuhan RAM yang tersedia, port lokal, jumlah pemain, EULA, dan kompatibilitas Java sebelum menjalankan server lokal.
- Secara default membatasi satu server lokal aktif; menjalankan server kedua memerlukan konfirmasi.

## Mode Hosting

| Mode | Tempat proses Java berjalan | Koneksi yang digunakan | Catatan |
|---|---|---|---|
| Local | Perangkat Android | Proses lokal Android | Memerlukan Java runtime yang kompatibel dengan Android dan perangkat. |
| Remote | Mesin host lain | SSH | Java harus tersedia di host; server JAR diunggah dari perangkat saat diperlukan. |

**Penting:** menjalankan server pada remote host tidak otomatis membuat server dapat diakses dari internet. Pemilik host tetap perlu mengatur firewall, jaringan, dan router sesuai lingkungannya.

## Software Server yang Didukung

Status berikut menjelaskan cakupan implementasi resolver/download dan launcher pada source saat ini, bukan jaminan bahwa setiap versi telah berhasil dijalankan.

| Software | Status implementasi |
|---|---|
| Vanilla | Resolusi versi dan download server JAR otomatis tersedia di source. |
| Paper | Resolusi build stabil dan download otomatis tersedia di source. |
| Folia | Resolusi build stabil dan download otomatis tersedia di source. |
| Purpur | Resolusi build terbaru dan download otomatis tersedia di source. |
| Fabric | Resolusi versi dan download bootstrap server tersedia di source. |
| Spigot | Impor manual runnable JAR; BuildTools belum terintegrasi. |
| Forge | Integrasi installer, library, dan launch arguments belum tersedia. |
| NeoForge | Integrasi installer, library, dan launch arguments belum tersedia. |
| Quilt | Integrasi launcher profile/installer belum lengkap. |

Pengunduh memiliki pemeriksaan HTTPS, validasi JAR/ZIP, batas ukuran artefak, pemeriksaan checksum bila metadata tersedia, serta mekanisme staging saat mengganti JAR. Endpoint provider masih perlu diuji melalui build dan perangkat sebenarnya.

## Teknologi

- **Bahasa:** Kotlin
- **UI:** Jetpack Compose dan Material 3
- **Platform:** Android
- **Build:** Gradle Kotlin DSL, Android Gradle Plugin
- **SSH:** JSch (`com.github.mwiede:jsch`)
- **Credential storage:** Android Keystore dengan AES-GCM
- **Asynchronous work:** Kotlin Coroutines
- **Local process:** Java `ProcessBuilder` dan Android Foreground Service

## Persyaratan

| Komponen | Versi / nilai |
|---|---|
| Minimum Android SDK | 26 (Android 8.0) |
| Compile SDK | 36 |
| Target SDK | 28 |
| JDK untuk build | 17 |
| Android Gradle Plugin | 9.3.1 |
| Kotlin | 2.4.21 |
| Compose BOM | 2026.09.00 |
| Gradle | 9.5.0 |

Target SDK aplikasi saat ini sengaja berada di API 28 untuk kebutuhan eksekusi Java runtime dari penyimpanan privat. Konfigurasi ini memiliki konsekuensi distribusi dan **saat ini tidak ditujukan untuk publikasi Google Play**. Kompatibilitas eksekusi runtime juga tetap perlu diuji pada tiap versi Android dan perangkat.

## Build dari Source

1. Clone repository atau unduh source code.
2. Buka folder `NexaHostAndroid` sebagai project di Android Studio.
3. Pastikan JDK 17 dan Android SDK 36 tersedia.
4. Jalankan Gradle Sync.
5. Build debug APK menggunakan perintah berikut dari root project:

```bash
./gradlew :app:assembleDebug
```

Di Windows PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug
```

Jika build berhasil, APK debug diharapkan berada di:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Project menggunakan script bootstrap `gradlew` dan `gradlew.bat` khusus; Gradle 9.5.0 akan digunakan. Jika versi tersebut belum tersedia secara lokal, script akan mengunduh distribusi yang dipatok dan memverifikasi SHA-256 sebelum mengekstraknya.

## Cara Memulai

### Hosting lokal

1. Jalankan NexaHost dan selesaikan setup awal.
2. Pilih folder workspace melalui Android Storage Access Framework.
3. Impor Java runtime ZIP yang memang dibuat untuk Android dan ABI perangkat.
4. Buka Dashboard dan buat profil server.
5. Pilih versi Minecraft, loader yang tersedia, resource profile, dan konfigurasi server.
6. Baca dan setujui Minecraft EULA sebelum menjalankan server.
7. Download atau impor software server, lalu tekan Start.
8. Gunakan **Open Full Console** untuk melihat log dan mengirim command, atau **Open File Manager** untuk mengelola file server.

### Hosting melalui remote host

1. Siapkan mesin remote dengan SSH server aktif dan Java tersedia.
2. Buka Dashboard → Settings → Host Devices.
3. Tambahkan host dengan alamat, port SSH, username, dan metode autentikasi.
4. Gunakan aksi **Trust host key** dan periksa fingerprint sebelum menyimpan kepercayaan host.
5. Pilih remote host saat membuat atau mengedit profil server.
6. Siapkan server JAR pada aplikasi, lalu jalankan server. NexaHost akan mengunggah JAR ke host saat dibutuhkan.

Nama menu dapat sedikit berubah mengikuti versi UI. Untuk remote host, File Manager saat ini tetap menampilkan salinan lokal di perangkat Android, bukan browsing direktori remote secara langsung.

## Struktur Proyek

```text
NexaHostAndroid/
├── app/
│   └── src/main/
│       ├── java/com/nexahost/app/
│       │   ├── data/          # Profil server dan host device
│       │   ├── runtime/       # Java runtime, artifact, proses lokal/remote, SSH
│       │   ├── security/      # Penyimpanan credential terenkripsi
│       │   ├── service/       # Foreground service untuk server lokal
│       │   ├── storage/       # Workspace dan operasi file
│       │   └── ui/            # Compose screens dan dialogs
│       ├── res/               # Resource dan icon aplikasi
│       └── AndroidManifest.xml
├── README.md
├── CHANGELOG.md
├── PROJECT_AUDIT_HANDOFF.md
└── LIQUIDGLASS-REFERENCE.md
```

## Batasan Saat Ini

Hal-hal berikut belum boleh dianggap selesai atau tervalidasi:

- **Build dan uji perangkat:** APK belum dikonfirmasi berhasil dibangun dan belum diuji pada perangkat Android fisik dalam audit source ini.
- **Java runtime:** `java -version` hanya pemeriksaan awal; kompatibilitas Minecraft, native library, mod, plugin, dan runtime Android belum terbukti.
- **Android background limits:** kebijakan baterai/OEM dan pembatasan child process dapat menghentikan proses. Pengaturan foreground service belum menggantikan pengujian perangkat.
- **Remote host:** belum ada pre-check RAM/port remote; exit code proses remote tidak tersedia; koneksi SSH yang terputus dapat membuat status menjadi `DISCONNECTED`; host key dan algoritma autentikasi tertentu perlu diuji.
- **File Manager remote:** belum ada SFTP browsing. File Manager hanya mengelola staging copy lokal, bukan world/plugin/mod di host remote.
- **Workspace:** folder `.NexaHost` yang dipilih pengguna belum menjadi mirror sinkron dari seluruh file server aktif.
- **Network exposure:** port forwarding, NAT traversal, firewall diagnosis, dan tes koneksi pemain dari internet belum diimplementasikan.
- **Loader tertentu:** Forge, NeoForge, dan beberapa konfigurasi Quilt membutuhkan installer/launch profile khusus yang belum selesai.
- **Reliability:** pemulihan proses otomatis setelah aplikasi/service dihentikan, download resumable/durable, backup terjadwal, RCON, dan live resource graphs belum tersedia.

Lihat [`PROJECT_AUDIT_HANDOFF.md`](PROJECT_AUDIT_HANDOFF.md) untuk catatan audit teknis dan daftar pengujian lanjutan. Riwayat perubahan ada di [`CHANGELOG.md`](CHANGELOG.md).

## Kredit

Dibuat oleh **@CihuyAkzYT**.

- YouTube: [youtube.com/@cihuyakzyt](https://youtube.com/@cihuyakzyt)
- Referensi visual Liquid Glass: [ybouane/liquidglass](https://github.com/ybouane/liquidglass) — NexaHost hanya mengadaptasi idenya pada bottom navigation menggunakan Jetpack Compose; library web/WebGL tersebut tidak disematkan sebagai dependency aplikasi.

---

---

*NexaHost Android · Version 0.1.0 · Experimental source project*
