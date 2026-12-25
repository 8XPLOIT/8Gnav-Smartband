# Band9ProNav

Alternatif navigasi Google Maps untuk **Xiaomi Smart Band 9 Pro** (HyperOS / Xiaomi Vela JS Quick App, layar AMOLED 336x480 piksel, Bluetooth 5.4 tanpa Wi-Fi).

Proyek ini terdiri atas dua komponen yang terhubung lewat `@system.interconnect` di atas Mi Fitness:

1. `android-bridge/` (Kotlin): menangkap notifikasi navigasi aktif Google Maps lewat `NotificationListenerService`, mengurai jarak, arah belokan, nama jalan, ETA, dan sisa perjalanan, lalu mengirim JSON ke band via Xiaomi XMS Wearable SDK.
2. `watch-app/` (Xiaomi Vela JS Quick App): menampilkan panah navigasi, jarak, nama jalan, ETA, kontrol `AOD ON/OFF` (`setKeepScreenOn`), serta getaran jarak dekat (`<= 120 m`).

## Catatan penting SDK dan build di GitHub Actions

Library **Xiaomi XMS Wearable SDK** (`xms-wearable*.jar` atau `.aar`) bersifat proprietary sehingga tidak tersedia di Maven Central publik. Untuk menjaga build GitHub Actions tetap berhasil pada percobaan pertama, `android-bridge/app/build.gradle.kts` otomatis memilih salah satu mode:

- **Mode simulasi (`src/stub/java`)**: aktif otomatis saat `android-bridge/app/libs/` belum berisi `.jar`/`.aar` Xiaomi. APK tetap terbangun, bisa dipasang di ponsel untuk menguji parsing notifikasi Google Maps dan simulator UI secara langsung.
- **Mode wearable asli (`src/xms/java`)**: aktif otomatis begitu file `.jar` atau `.aar` dari `xms-wearable-sdk.zip` dimasukkan ke `android-bridge/app/libs/`.

## Langkah build di GitHub

1. Buat repository baru di GitHub (disarankan private bila menyimpan SDK vendor di `libs/`).
2. Ekstrak ZIP ini lalu unggah seluruh isi folder `band9pro-nav/` ke root repository.
3. Buka tab **Actions**:
   - Workflow **Build Android Bridge** langsung berjalan dan menghasilkan artefak APK (`Band9ProNav-android-apk`) serta `build-info`.
   - Workflow **Verify Watch App** memeriksa kecocokan `package` / `applicationId`, validitas JSON, kelengkapan aset PNG, dan menjalankan unit test `watch-app/tests/navParser.test.mjs`.

## Penyelarasan tanda tangan APK dan `.rpk`

Komunikasi Bluetooth `@system.interconnect` lewat Mi Fitness akan ditolak bila `package` dan sertifikat antara APK dan `.rpk` berbeda.

Jalankan skrip berikut secara lokal untuk membuat satu pasang kunci seragam:

```bash
chmod +x scripts/generate-signing-keys.sh
./scripts/generate-signing-keys.sh
```

Simpan nilai base64 `release.jks` dan kredensial ke **GitHub Repository Settings -> Secrets and variables -> Actions**:

- `SIGNING_JKS_BASE64`: output `base64 -w 0 release.jks` (Linux) atau `base64 -i release.jks` (macOS)
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`
- `VELA_CERT_PEM`: isi `watch-app/sign/certificate.pem`
- `VELA_PRIVATE_PEM`: isi `watch-app/sign/private.pem`

Jangan pernah meng-commit `release.jks`, `release.p12`, atau `private.pem` ke repository.

## Mengaktifkan build `.rpk` otomatis di GitHub Actions

Kompilasi `.rpk` memakai toolchain resmi Xiaomi Vela (AIoT-IDE / CLI komunitas seperti `oryonatan/xiaomi-band-development`). Karena toolchain Vela tidak tersedia sebagai paket tunggal standar di Maven/npm tanpa setup lokal, workflow `verify-watch-app.yml` secara default hanya memvalidasi sumber dan mengemas artefak `watch-app-source`.

Bila sudah memiliki perintah CLI build yang terpasang di runner atau skrip kustom, tambahkan Variable repository `VELA_BUILD_CMD` di GitHub Settings -> Actions -> Variables (contoh: perintah kompilasi di dalam direktori `watch-app/`). Workflow akan menulis `VELA_CERT_PEM` dan `VELA_PRIVATE_PEM`, menjalankan `VELA_BUILD_CMD`, lalu mengunggah file `.rpk` sebagai artefak.

Alternatif tanpa CI untuk `.rpk`: unduh artefak `watch-app-source`, salin `certificate.pem` dan `private.pem` ke `watch-app/sign/`, build menjadi `.rpk` di AIoT-IDE, lalu sideload ke Smart Band 9 Pro memakai AstroBox atau Notify for Xiaomi.

## Konfigurasi ponsel (terutama HyperOS)

1. Pasang APK `Band9ProNav` dan pastikan Mi Fitness sudah terhubung dengan Xiaomi Smart Band 9 Pro.
2. Aktifkan **Akses Notifikasi** untuk `Band9ProNav`.
3. Aktifkan **Mulai otomatis (Autostart)** dan setelan baterai **Tanpa pembatasan** untuk `Band9ProNav` dan **Mi Fitness**.
4. Saat navigasi Google Maps berjalan, status di `Band9ProNav` akan menampilkan payload JSON terbaru.
