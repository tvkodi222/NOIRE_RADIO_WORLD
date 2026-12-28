#!/data/data/com.termux/files/usr/bin/bash
cd ~/NOIRE_RADIO_WORLD
OUT=eq_dijagnostika.txt

{
echo "=== UREDJAJ ==="
getprop ro.product.manufacturer
getprop ro.product.model
getprop ro.build.version.release
getprop ro.build.version.sdk

echo
echo "=== AUDIO FEATURE PODRSKA ==="
pm list features 2>/dev/null | grep -i audio

echo
echo "=== AUDIO FLINGER EFEKTI ==="
dumpsys media.audio_flinger 2>/dev/null | grep -iE "effect|dynamics|session|chain" | head -120

echo
echo "=== AUDIO SESIJE ==="
dumpsys audio 2>/dev/null | grep -iE "session|effect|player" | head -80

echo
echo "=== AUDIOEFFECTS.KT ==="
sed -n '1,160p' app/src/main/java/com/noire/radioworld/audio/AudioEffects.kt

echo
echo "=== SERVIS ==="
grep -n "AudioEffects\|setAudioSessionId\|ExoPlayer\|setAudioAttributes" \
  app/src/main/java/com/noire/radioworld/player/RadioPlaybackService.kt
} > "$OUT" 2>&1

echo "Sada pusti radio stanicu u aplikaciji."
echo "Snimam logcat 15 sekundi..."
logcat -c 2>/dev/null
logcat -v time > /tmp/noire_eq_log.txt &
LOGPID=$!
sleep 15
kill $LOGPID 2>/dev/null

{
echo
echo "=== LOGCAT: AUDIO / EFFECT / PLAYER ==="
grep -iE "AudioEffect|DynamicsProcessing|ExoPlayer|AudioTrack|AudioFlinger|AudioSession|FATAL|AndroidRuntime" \
  /tmp/noire_eq_log.txt | tail -200
echo
echo "=== LOGCAT: GRESKE ==="
grep -iE " E/| W/" /tmp/noire_eq_log.txt | tail -80
} >> "$OUT" 2>&1

cat "$OUT"
