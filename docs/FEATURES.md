# ForenPrint — status fitur

## Actual (diimplementasikan)

| Area | Status |
|---|---|
| Navigasi Beranda / Ambil Foto / Arsip / Laporan + menu sekunder | Ya |
| Tema Material Components light enterprise (radius 6dp, border 1dp) | Ya |
| CameraX preview + capture + Photo Picker impor | Ya |
| Room entities + repository + audit event | Ya |
| Enkripsi file AEAD (Android Keystore AES-GCM) + field sensitif | Ya |
| Quality gate heuristik setelah foto (bukan NFIQ; tidak memalsukan Fokus/Light live) | Ya |
| Enhancement lokal grayscale/denoise/contrast/threshold (Bitmap) | Ya |
| Pemeriksaan tab Asli/Bersih/HP/Detail | Ya |
| Perbandingan visual A/B edukatif — selalu INCONCLUSIVE untuk identitas | Ya |
| Registrasi + consent + arsip search (tap → pemeriksaan) | Ya |
| Laporan + ekspor PDF A4 offline | Ya |
| Asisten AI opsional + fallback lokal | Ya |
| Backend proxy DeepSeek (Node/TS) dengan validasi schema & reject PII | Ya |
| Backup biometrik otomatis dinonaktifkan | Ya |
| Purge otomatis sampel sintetis/demo | Ya |

## Dihapus / tidak tersedia (sengaja)

| Area | Catatan |
|---|---|
| Auto-seed fixture sintetis / DemoSeeder | Dihapus — instalasi baru mulai dari 0 |
| SourceAFIS / adapter biometrik | Dihapus dari runtime |
| Contactless biometric SDK stub | Dihapus |
| Flash auto / overlay simulasi | Dihapus dari UI |
| Klaim skor kecocokan / AFIS / bukti hukum | Sengaja tidak |

## Not implemented

| Area | Catatan |
|---|---|
| AFIS resmi / pencarian 1:N populasi | Sengaja tidak |
| Klaim DPI 500 PPI dari metadata/resize | Sengaja tidak |
| Generative AI / inpainting / super-resolution pada gambar | Sengaja tidak |
| Unggah biometrik / analytics tracker | Sengaja tidak |
| OpenCV native `.so` bundling | Opsional; pipeline Bitmap |
| Auto-capture & deteksi kualitas tersertifikasi | Tidak diklaim |

## Validasi perangkat yang disarankan

1. Izin kamera deny/allow, rotasi, process death saat capture.
2. Simpan sampel → proses → pastikan hash asli stabil.
3. Bandingkan dua sampel user → INCONCLUSIVE (edukatif).
4. Cabut consent / hapus arsip membersihkan file terkait.
5. Ekspor PDF offline dengan AI off.
6. Proxy: valid/invalid schema, PII reject, AI off fallback.
7. Beranda kosong setelah fresh install (tanpa angka demo).
