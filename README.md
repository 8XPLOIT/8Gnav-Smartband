# Band9Pro Nav OSM

Aplikasi navigasi Android berbasis Kotlin dan OpenStreetMap (`osmdroid` + OSRM + Nominatim) tanpa API key berbayar, dirancang untuk meneruskan notifikasi belokan kontras tinggi (hitam, putih, merah) ke **Xiaomi Smart Band 9 Pro** melalui mirroring notifikasi Mi Fitness.

## Fitur Utama

- **Peta OSM & Mode Gelap:** Filter invert malam hemat silau dan tekan lama di peta untuk memilih tujuan langsung.
- **Pencarian & Routing Gratis:** Geocoding Nominatim dan routing OSRM (`driving`, `cycling`, `walking`) plus input koordinat `lat, lon`.
- **Simulasi & GPS Langsung:** `NavigationService` foreground location (Android 14/15 compatible) dengan deteksi keluar jalur dan reroute otomatis.
- **Pulsa Belokan Mi Fitness:** Memisahkan notifikasi ongoing senyap dari pulsa notifikasi prioritas tinggi saat ganti manuver atau mendekati tikungan (<120 m) supaya Mi Fitness konsisten menampilkan banner di jam.
- **Ikon Manuver Kontras Tinggi:** 20 ikon PNG 128x128 supersampled yang dirender ke `largeIcon` 192x192 berlatar hitam murni dengan border merah saat manuver dekat.
- **Bridge Opsional:** `MapsBridgeListenerService` dapat diaktifkan di Pengaturan untuk meneruskan notifikasi Google Maps, OsmAnd, atau Waze.

## Build Otomatis via GitHub Actions

Workflow berada di `.github/workflows/build-apk.yml` dan memakai JDK 17 + Gradle 8.9 (tanpa bergantung pada `gradle-wrapper.jar`).

- Artifact APK debug disimpan dengan `retention-days: 2`, `overwrite: true`, dan `cache-disabled: true` agar pemakaian kuota storage Actions tetap minimal.
- Jika kuota storage artifact akun GitHub penuh (0.5 GB free tier), hapus artifact lama di tab **Actions -> Workflow runs** sebelum menjalankan build baru.

## Setup di Xiaomi Smart Band 9 Pro (Mi Fitness / HyperOS)

1. Instal `app-debug.apk` hasil build GitHub Actions.
2. Buka **Mi Fitness -> Perangkat -> Notifikasi aplikasi**, aktifkan **Band9Pro Nav OSM**.
3. Di HP HyperOS, buka info aplikasi **Band9Pro Nav OSM** lalu ubah **Penghemat baterai** menjadi **Tanpa pembatasan** agar GPS latar belakang tidak dimatikan.
4. Tekan ikon gear -> **Tes Notifikasi ke Band** untuk memastikan ikon belokan merah-hitam muncul di layar 336x480 Smart Band 9 Pro.

## Build Lokal

Proyek memakai `gradle-8.9` (`AGP 8.7.2`, `Kotlin 2.0.21`, `compileSdk 35`, `minSdk 26`). Buka folder di Android Studio atau jalankan:

```bash
gradle wrapper --gradle-version 8.9
./gradlew :app:assembleDebug
```
