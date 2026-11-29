# ForenPrint — status fitur

## Actual (diimplementasikan)

| Area | Status |
|---|---|
| Navigasi Beranda / Ambil Foto / Arsip / Laporan + menu sekunder | Ya |
| Tema light enterprise, string ID + EN, About `Dibuat oleh Rasi ❤️` | Ya |
| CameraX preview + capture + Photo Picker impor | Ya |
| Room entities + repository + audit event | Ya |
| Enkripsi file AEAD (Android Keystore AES-GCM) + field sensitif | Ya |
| Quality gate heuristik (bukan NFIQ) | Ya |
| Enhancement lokal grayscale/denoise/contrast/threshold (Bitmap, OpenCV-compatible ops) | Ya |
| Pemeriksaan tab Asli/Bersih/HP/Detail | Ya |
| Perbandingan visual A/B, default INCONCLUSIVE bila skala tak terverifikasi | Ya |
| Registrasi + consent + arsip search | Ya |
| Laporan + ekspor PDF A4 offline | Ya |
| Asisten AI opsional + fallback lokal | Ya |
| Backend proxy DeepSeek (Node/TS) dengan validasi schema & reject PII | Ya |
| Backup biometrik otomatis dinonaktifkan | Ya |
| Fixture sintetis berlabel demo | Ya |

## Experimental

| Area | Status |
|---|---|
| SourceAFIS comparison adapter | Stub → selalu INCONCLUSIVE sampai skala/input divalidasi |
| Contactless capture SDK | Interface + `UnavailableContactlessAdapter` (tidak dibundle) |

## Not implemented

| Area | Catatan |
|---|---|
| AFIS resmi / pencarian 1:N populasi | Sengaja tidak |
| Klaim DPI 500 PPI dari metadata/resize | Sengaja tidak |
| Generative AI / inpainting / super-resolution pada gambar | Sengaja tidak |
| Unggah biometrik / analytics tracker | Sengaja tidak |
| OpenCV native `.so` bundling | Opsional; pipeline Bitmap setara operasi terdokumentasi |
| Auto-capture & deteksi kualitas tersertifikasi | Tidak diklaim |

## Validasi perangkat yang disarankan

1. Izin kamera deny/allow, rotasi, process death saat capture.
2. Simpan sampel → proses → pastikan hash asli stabil.
3. Bandingkan dua sampel sintetis → INCONCLUSIVE + badge DEMO.
4. Cabut consent / hapus arsip membersihkan file terkait.
5. Ekspor PDF offline dengan AI off.
6. Proxy: valid/invalid schema, PII reject, AI off fallback.
