# ForenPrint — Registrasi & Analisis Sidik Jari

Prototipe Android native (Kotlin) untuk registrasi dan pemeriksaan citra sidik jari secara **lokal**. Edukasi / pemeriksaan dengan sampel sintetis atau sampel berizin — **bukan** AFIS resmi, **bukan** alat pembuktian hukum, **bukan** alat identifikasi publik.

**Dibuat oleh Rasi ❤️**

## Stack

- Kotlin, AndroidX, XML/ViewBinding, Material (light)
- CameraX, Room, Coroutines/Flow, PdfDocument, Android Keystore
- Gradle Kotlin DSL, JDK 17, minSdk 24, compile/targetSdk 34
- Backend opsional: Node.js LTS + TypeScript (proxy DeepSeek)

Package: `id.rasi.forenprint`

## Cara menjalankan aplikasi

### Prasyarat

- Android Studio Hedgehog+ atau SDK command-line
- JDK 17+
- Android SDK Platform 34 + Build-Tools 34

```bash
# sesuaikan sdk.dir
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

Install APK debug ke perangkat/emulator, lalu buka ForenPrint.

### Alur singkat

1. **Beranda** — ringkasan dari database nyata (0 saat baru).
2. **Ambil Foto** — CameraX atau impor Photo Picker; konfirmasi sebelum simpan.
3. **Pemeriksaan** — tab Asli / Bersih / Hitam Putih / Detail; proses lokal.
4. **Registrasi** — ID internal, label opsional, posisi jari, consent.
5. **Arsip / Bandingkan / Laporan** — lokal; PDF via share sheet.
6. **Asisten AI** — off default; hanya fakta nonidentifying ke proxy.

## Backend DeepSeek (opsional)

```bash
cd backend
cp .env.example .env   # isi DEEPSEEK_API_KEY hanya di server (.env di-gitignore)
npm install
npm test
npm run build && npm start
```

- Secret **hanya** di `backend/.env` / secret manager — **tidak** di APK, assets, Gradle, atau Git.
- Build **debug** mengarah ke proxy lokal `http://10.0.2.2:8080` (emulator) dan mengaktifkan Asisten AI tanpa field API key di UI.
- Client memanggil proxy aplikasi (`/v1/summary`), bukan endpoint provider di UI.
- Tanpa key / AI off → fallback template lokal.

Lihat `backend/.env.example` dan `config` di kit aset untuk placeholder.

## Dependensi & lisensi (utama)

| Komponen | Lisensi |
|---|---|
| AndroidX / Material / CameraX / Room / Navigation | Apache 2.0 |
| Kotlin / Coroutines | Apache 2.0 |
| OkHttp | Apache 2.0 |
| Express / Helmet / Zod (backend) | MIT |
| Enhancement | Bitmap pipeline setara operasi OpenCV terdokumentasi (tanpa binary proprietary) |

## Keamanan & batasan

- File sampel di internal storage, dienkripsi AEAD (Keystore).
- Backup otomatis dinonaktifkan; permission minimal.
- AI tidak menerima gambar, template, minutiae, hash, identitas, EXIF.
- Perbandingan default visual / INCONCLUSIVE; adapter SourceAFIS = stub eksperimental.
- Contactless SDK khusus **tidak** dibundle (adapter unavailable).
- Detail fitur: [docs/FEATURES.md](docs/FEATURES.md)

## Aset & brief

Brief dan aset desain berasal dari `ForenPrint_Prompt_Kit` (logo, ikon, ilustrasi, token warna). Ikuti prompt master; angka di mockup konsep bukan hasil nyata.

## Tes

```bash
./gradlew :app:testDebugUnitTest
cd backend && npm test
```

Laporkan hasil aktual environment Anda. Instrumented test memerlukan perangkat/emulator.
