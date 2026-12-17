# Dagtaken

Android-widget die de taken uit je Obsidian daily note van vandaag toont als afvinklijst.

Er zijn twee apps, uit dezelfde code, die je naast elkaar kunt installeren:
- **Dagtaken** (`Dagtaken.apk`): de widget met je taken van vandaag.
- **Dagtaken Memo** (`Dagtaken-Memo.apk`, groen pictogram): dezelfde widget, met een microfoon om memo's in te spreken.

- Tik op een taak: `- [ ]` wordt `- [x]` (en terug), meteen in het bestand zelf.
- Tik op de datum: opent de note in Obsidian.
- Pijl rechtsboven: meteen vernieuwen.
- Microfoon (alleen Dagtaken Memo): spreek een memo in. Die komt als bolletje (`- ...`) onderaan een aparte notitie (standaard `Voice memos.md` in de vault), los van je daily note. Lukt spreken niet, dan kun je het intypen.
- Widget "Memo inspreken" (alleen Dagtaken Memo): enkel een grote microfoonknop, voor op je startscherm of je vergrendelscherm.
- Losse knop (alleen Dagtaken Memo): lang drukken op het app-pictogram > "Memo inspreken" > naar het startscherm slepen.
- Werkt vanzelf bij zodra het bestand op de telefoon verandert, en net na middernacht.

## Instellen
1. Open de app Dagtaken en kies de map van je vault (de map die Obsidian gebruikt).
2. Vul de map van de daily notes in (standaard `Daily note`) en het datumformaat (standaard `YYYY-MM-DD`).
3. Dagtaken Memo: geef de app toegang tot de microfoon (wordt gevraagd bij het openen), zodat inspreken ook op het vergrendelscherm werkt. Kies eventueel een andere notitie voor voice memos (standaard `Voice memos.md`; mag ook in een map, bv. `Notities/Voice memos.md`).
4. Tik op "Opslaan en testen".
5. Voeg de widget toe: lang drukken op het startscherm > Widgets > Dagtaken.

## Bouwen
Elke push naar `main` bouwt via GitHub Actions `Dagtaken.apk` en `Dagtaken-Memo.apk` en zet ze bij de Releases.
Nieuwste versies: `https://github.com/<gebruiker>/<repo>/releases/latest/download/Dagtaken.apk` en `.../Dagtaken-Memo.apk`
