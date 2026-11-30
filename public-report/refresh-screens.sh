#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT/previews"
map=(
  "beranda:01-beranda"
  "ambil-foto:02-ambil-foto"
  "pemeriksaan:03-pemeriksaan"
  "perbandingan:04-perbandingan"
  "arsip:05-arsip"
  "laporan:06-laporan"
  "asisten-ai:07-asisten-ai"
  "tentang:08-tentang"
)
for pair in "${map[@]}"; do
  src=${pair%%:*}; dst=${pair##*:}
  google-chrome-stable --headless=new --disable-gpu --hide-scrollbars \
    --window-size=438,900 \
    --screenshot="$ROOT/screens/${dst}.png" \
    "file://$ROOT/previews/${src}.html" >/dev/null 2>&1
  echo "updated screens/${dst}.png"
done
echo "Gallery ready at: $(cat "$ROOT/PUBLIC_URL.txt" 2>/dev/null || echo local:8787)"
