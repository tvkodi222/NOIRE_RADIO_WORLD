import urllib.request
import re
import time
from datetime import datetime

URL = "http://stream-uk1.radioparadise.com/mp3-192"
MAX_SECONDS = 120
MAX_BLOCKS = 1000

def log(text):
    print(text, flush=True)
    with open("radioparadise_icy_report.txt", "a", encoding="utf-8") as f:
        f.write(text + "\n")

open("radioparadise_icy_report.txt", "w").close()

req = urllib.request.Request(URL, headers={
    "Icy-MetaData": "1",
    "User-Agent": "Mozilla/5.0 NOIRE-RADIO-WORLD"
})

log("=== NOIRE RADIO WORLD / BIGFM ICY TEST ===")
log("START: " + datetime.now().isoformat())

try:
    with urllib.request.urlopen(req, timeout=30) as r:
        interval = int(r.headers.get("icy-metaint", "0"))

        log("HTTP STATUS: " + str(r.status))
        log("FINAL URL: " + r.url)
        log("ICY INTERVAL: " + str(interval))
        log("ICY NAME: " + str(r.headers.get("icy-name")))

        if interval <= 0:
            raise RuntimeError("ICY metaint nije pronađen")

        start = time.monotonic()
        previous = None
        found = 0

        for i in range(1, MAX_BLOCKS + 1):
            if time.monotonic() - start >= MAX_SECONDS:
                log("VREMENSKI LIMIT DOSTIGNUT")
                break

            audio = r.read(interval)
            if len(audio) != interval:
                log("STREAM PREKINUT")
                break

            length = r.read(1)
            if not length:
                log("NEMA METADATA LENGTH")
                break

            size = length[0] * 16
            if size == 0:
                continue

            raw = r.read(size)
            if len(raw) != size:
                log("NEPOTPUN METADATA BLOK")
                break

            metadata = raw.rstrip(b"\0").decode(
                "utf-8", errors="replace"
            )

            match = re.search(
                r"StreamTitle='(.*?)';", metadata
            )

            if not match:
                continue

            title = match.group(1).strip()

            if title and title != previous:
                previous = title
                found += 1
                log(f"BLOK {i}: {title}")

        log("UKUPNO PROMENA: " + str(found))

        if found == 0:
            log("NIJEDAN StreamTitle NIJE PRONAĐEN")

except Exception as e:
    log("ERROR: " + repr(e))

log("=== TEST ZAVRŠEN ===")
