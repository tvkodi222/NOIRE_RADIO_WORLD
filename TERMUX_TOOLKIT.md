# Termux alatni set za Noire Radio

## Provera stanice
curl -I "URL"
ffprobe -hide_banner "URL"
curl -s "URL" | head

## Radio Browser API
curl -s "https://de1.api.radio-browser.info/json/stations/search?name=JAZZ&limit=5" | jq '.[] | {name, url_resolved, codec, bitrate}'

## Pretraga koda
rg -n "FavoriteStore|RadioPlaybackService" app/src/main

## JSON i YAML
jq . fajl.json
yq . fajl.yaml

## Mreza
dig пример.com
whois пример.com
nmap -sT 192.168.1.1

## Fajlovi
fd naziv
bat fajl.kt
ncdu ~/NOIRE_RADIO_WORLD

## Log aplikacije
cat /storage/emulated/0/Android/data/com.noire.radioworld/files/noire_crash.txt
