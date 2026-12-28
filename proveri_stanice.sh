#!/data/data/com.termux/files/usr/bin/bash
set -e
cd ~/NOIRE_RADIO_WORLD

echo "=== 1. Trenutni title() ==="
grep -n "fun title" app/src/main/java/com/noire/radioworld/SavedStation.kt

echo "=== 2. Prisilna popravka ==="
python3 - <<'PY'
p='app/src/main/java/com/noire/radioworld/SavedStation.kt'
s=open(p).read()
import re
s=re.sub(r'fun title\(\): String = .*',
         'fun title(): String = if (name.isNotBlank()) name else url', s)
open(p,'w').write(s)
print('title() sada:', [l for l in s.splitlines() if 'fun title' in l][0])
PY

echo "=== 3. Verzija ==="
grep -n "versionCode\|versionName" app/build.gradle.kts
sed -i 's/versionCode = 26/versionCode = 27/' app/build.gradle.kts

echo "=== 4. Build ==="
./gradlew assembleDebug

echo "=== 5. Da li APK jos sadrzi Nepoznatu ==="
if unzip -p app/build/outputs/apk/debug/app-debug.apk classes.dex | strings | grep -q "Nepoznata stanica"; then
  echo "PROBLEM: stari string je JOS u APK"
else
  echo "OK: stringa 'Nepoznata stanica' nema u APK"
fi

echo "=== 6. Instalirana verzija ==="
dumpsys package com.noire.radioworld 2>/dev/null | grep -m1 versionCode || true

echo "=== 7. Instalacija ==="
termux-open --view --content-type application/vnd.android.package-archive app/build/outputs/apk/debug/app-debug.apk
