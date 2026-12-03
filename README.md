# ForenPrint — Analisis Sidik Jari (Online AI)

Aplikasi Android native (Kotlin) untuk analisis sidik jari **online** via OpenAI Vision (proxy server). Bukan AFIS resmi, bukan alat bukti hukum.

**Dibuat oleh Rasi ❤️**

## Menu

**Home · Kamera · Hasil · History · Database**

## Alur

1. **Kamera** — ambil dari kamera atau galeri → analisis AI otomatis.
2. **Hasil** — ringkasan, pemetaan titik edukatif, vektor SVG hitam-putih; cocokkan ke DB lokal.
3. Jika **ada** di database → data orang langsung tampil.
4. Jika **tidak ada** → opsi Save + isi detail orang (label/catatan lokal).
5. **History** — buka ulang hasil; **Compare** hingga 5 sampel (add/remove) via AI.
6. **Database** — daftar entri lokal tersimpan.

## Stack

- Kotlin, AndroidX, ViewBinding, Material light (`#233B56`)
- CameraX, Room, Coroutines/Flow, OkHttp
- Backend: Node.js + Express + OpenAI (`gpt-4o-mini` vision)
- JDK 17, minSdk 24, targetSdk 34 — package `id.rasi.forenprint`

## Build APK

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Backend OpenAI (wajib untuk AI)

```bash
cd backend
cp .env.example .env   # isi OPENAI_API_KEY saja di sini
npm install && npm test
npm run build && npm start
```

- Key **hanya** di `backend/.env` (gitignored) — **tidak** di APK / Git / UI.
- Debug APK memakai proxy **HTTPS** publik (tunnel ke backend). `10.0.2.2` hanya untuk emulator, tidak untuk HP fisik.
- Endpoint: `GET /health`, `POST /v1/analyze`, `POST /v1/compare-ai`, `POST /v1/summary`.
- **Rotate key** jika pernah dipaste di chat/ticket.

## Keamanan & batasan

- Produksi harus HTTPS; key tidak pernah di APK.
- File sampel di internal storage (AEAD/Keystore).
- Matching lokal = overlap tag edukatif, bukan identifikasi forensik.
- Detail: [docs/FEATURES.md](docs/FEATURES.md)

## Lisensi utama

AndroidX / Material / CameraX / Room / Navigation / OkHttp / Kotlin — Apache 2.0 · Express / Zod — MIT
