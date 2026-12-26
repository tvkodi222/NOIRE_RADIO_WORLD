#!/data/data/com.termux/files/usr/bin/bash
cd ~/NOIRE_RADIO_WORLD
OUT="$HOME/globe_diag.txt"
{
  echo "=== DATUM ==="
  date
  echo
  echo "=== FAJL ==="
  ls -l app/src/main/assets/globe.html
  echo
  echo "=== VERZIJA ==="
  grep -nE "versionCode|versionName" app/build.gradle.kts
  echo
  echo "=== KLJUCNE LINIJE U IZVORU ==="
  grep -nE "loadMarkers|addMarker|markers|playStation|AndroidBridge|geo_lat|geo_long|function pick|directPickFix" app/src/main/assets/globe.html | head -200
  echo
  echo "=== KLJUCNE LINIJE U APK ==="
  unzip -p app/build/outputs/apk/debug/app-debug.apk assets/globe.html 2>/dev/null | grep -nE "loadMarkers|addMarker|markers|directPickFix" | head -80
  echo
  echo "=== API TEST ==="
  curl -s --max-time 20 "https://de1.api.radio-browser.info/json/stations/search?has_geo_info=true&order=clickcount&reverse=true&limit=3" | head -c 1500
  echo
} > "$OUT"
cat "$OUT"
