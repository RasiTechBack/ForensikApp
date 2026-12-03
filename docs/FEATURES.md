# ForenPrint — status fitur (online AI)

## Navigasi (disederhanakan)

Home · Kamera · Hasil · History · Database

## Actual

| Area | Status |
|---|---|
| Mode online AI via proxy OpenAI (key **hanya** di `backend/.env`) | Ya |
| Kamera + Galeri → analisis AI langsung | Ya |
| Hasil: ringkasan, pemetaan titik edukatif, vektor SVG B/W | Ya |
| Cek database lokal (tag overlap) sebelum/sesudah scan | Ya |
| Simpan + detail orang (label/catatan lokal, tanpa NIK) | Ya |
| History + Compare AI hingga 5 sampel (add/remove) | Ya |
| Material enterprise light | Ya |

## Keamanan

- API key OpenAI **tidak** di APK / Git
- Rotate key jika pernah dipaste di chat
- Bukan AFIS resmi / bukan alat bukti hukum

## Run proxy

```bash
cd backend
cp .env.example .env   # isi OPENAI_API_KEY
npm install && npm run build && npm start
```

Debug APK memakai URL proxy HTTPS publik (tunnel ke `backend/` di port 8080).
Key OpenAI **tidak** masuk APK — hanya `backend/.env`.
HP fisik tidak bisa memakai `10.0.2.2` (itu loopback emulator saja).
