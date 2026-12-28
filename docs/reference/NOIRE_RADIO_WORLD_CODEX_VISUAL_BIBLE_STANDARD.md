# NOIRÉ RADIO WORLD — Codex Visual Bible: projektni radni standard

**Izvor:** *OpenAI Codex Visual Bible*, Mark J. Price, Packt Publishing (2026)  
**Namena:** primena metodologije rada sa AI coding agentom na Android projektu NOIRÉ RADIO WORLD.

> Ovaj dokument je operativna adaptacija metodologije knjige. Nije zamena za Android/Kotlin/Media3 zvaničnu dokumentaciju.

## 1. Osnovni princip

Svaka promena mora imati:
1. jasan cilj i ograničen obim;
2. unapred definisane kriterijume prihvatanja;
3. pregled relevantnog postojećeg koda;
4. najmanju razumnu implementaciju;
5. pregled diff-a;
6. odgovarajuće testove i proverljiv dokaz rezultata;
7. mogućnost povratka na poslednju ispravnu verziju.

Ne menjati više nepovezanih podsistema u jednom zadatku.

## 2. Standardni ciklus rada

### A. Brief / specifikacija
Pre izmene zabeležiti:
- problem koji rešavamo;
- očekivano ponašanje;
- fajlove i module koji smeju da se menjaju;
- šta ne sme da se menja;
- rizike i zavisnosti;
- kriterijume prihvatanja.

Ako zahtev nije dovoljno precizan, prvo napraviti plan i postaviti jedno konkretno pitanje umesto nagađanja.

### B. Pregled projekta
Pre pisanja koda:
- proveriti Git granu i `git status`;
- pregledati relevantne klase, resurse, Manifest i Gradle konfiguraciju;
- pronaći postojeći obrazac implementacije;
- proveriti verzije zavisnosti i kompatibilnost;
- ne pretpostavljati da fajl ili funkcija postoje.

### C. Plan u malim koracima
Podeliti zadatak na male, proverljive celine. Svaka celina treba da može zasebno da se pregleda i testira. Za veće izmene prvo prikazati plan, pa tek onda implementirati.

### D. Implementacija
- menjati samo fajlove potrebne za cilj;
- čuvati postojeću arhitekturu i kompatibilnost;
- izbegavati nepotrebne refaktore;
- ne dodavati biblioteke bez opravdanja;
- ne izmišljati API-je, rezultate testova ili podršku uređaja.

### E. Review
Posle izmene pregledati:
- `git diff --check`;
- `git diff --stat` i ceo relevantni diff;
- regresije i neobrađene greške;
- bezbednost podataka, dozvole i logovanje;
- usklađenost sa kriterijumima prihvatanja.

### F. Testiranje
Pokrenuti najrelevantnije dostupne provere:
- Gradle konfiguraciju i build;
- unit/instrumentation testove koji postoje;
- lint ili statičke provere ako su podešene;
- instalaciju i ručni test na ciljnom uređaju;
- proveru APK metapodataka i potpisa kada se radi release.

Test se označava kao **prošao** samo ako je stvarno izvršen i rezultat je dostupan. Ako nije izvršen, navesti **nije testirano**.

### G. Čuvanje i objava
- napraviti backup pre rizične izmene;
- commit-ovati samo proverene i povezane izmene;
- push-ovati na odgovarajuću granu;
- proveriti konkretan GitHub Actions run po commit SHA;
- preuzeti artifact i proveriti da postoji;
- proveriti potpis i instalaciju APK-a.

## 3. Kriterijumi prihvatanja za NOIRÉ RADIO WORLD

Za svaku funkciju definisati konkretne kriterijume. Primer za audio reprodukciju:
- stanica može da se pokrene i zaustavi;
- stanje plejera je pravilno prikazano u UI;
- reprodukcija se ponaša očekivano pri odlasku aplikacije u pozadinu;
- audio fokus i prekidi se obrađuju;
- media kontrole rade ako su deo zahteva;
- greške mreže i neispravni stream URL-ovi daju kontrolisano stanje;
- nema lažnog prikaza „reprodukuje se“ kada reprodukcija nije aktivna.

Ovi kriterijumi su primeri za projektno testiranje, ne tvrdnja da su funkcije već implementirane.

## 4. Posebna pravila za Android projekat

Knjiga daje metodologiju rada sa Codex-om, ali nije primarni izvor za Android API-je. Za tehničke činjenice koristiti aktuelne zvanične izvore:
- Android Developers dokumentaciju za platformu, servise, dozvole i lifecycle;
- AndroidX Media3 dokumentaciju za ExoPlayer, MediaSession i audio playback;
- Kotlin dokumentaciju za jezik i coroutines;
- Gradle i Android Gradle Plugin dokumentaciju za build/signing.

Ne zaključivati da je API podržan samo zato što primer iz knjige radi u drugom okruženju.

## 5. Pravila za AI coding agenta

Agent mora:
- prvo da analizira, a ne odmah da menja;
- da navede plan i fajlove koje namerava da menja;
- da poštuje postojeće projektne konvencije;
- da ne prepisuje kompletne fajlove bez potrebe;
- da prikaže sažetak promena i rezultate provera;
- da jasno odvoji proverene činjenice, pretpostavke i predloge;
- da stane i prijavi blokadu ako nedostaju podaci ili alat.

## 6. Predloženi šablon zadatka

```text
CILJ:
[Jedna konkretna promena]

KONTEKST:
[Relevantni fajlovi, postojeće ponašanje, verzije]

OGRANIČENJA:
[Šta ne sme da se menja]

PLAN:
[Koraci implementacije]

KRITERIJUMI PRIHVATANJA:
[Merljivi uslovi]

PROVERE:
[Komande/testovi koji moraju da se izvrše]

IZVEŠTAJ:
- Izmenjeni fajlovi:
- Šta je promenjeno:
- Testovi koji su izvršeni:
- Rezultati:
- Šta nije testirano:
- Rizici / sledeći korak:
```

## 7. Ograničenja izvora

*OpenAI Codex Visual Bible* je koristan za:
- strukturisanje zahteva;
- iterativnu izradu;
- review i testiranje;
- čuvanje radnih verzija;
- objavljivanje i proveru rezultata.

Ne koristiti ga kao autoritet za:
- aktuelne Android API-je;
- Media3 kompatibilnost i verzije;
- Gradle/AGP kompatibilnost;
- bezbednosne tvrdnje o Android platformi;
- tvrdnje o ponašanju konkretnog uređaja.

**Status:** metodologija proučena i prilagođena projektu; sadržaj dokumenta je radni standard, nije dokaz da je bilo koja funkcija aplikacije testirana.
