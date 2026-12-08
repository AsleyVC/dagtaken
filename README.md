# Dagtaken

Android-widget die de taken uit je Obsidian daily note van vandaag toont als afvinklijst.

- Tik op een taak: `- [ ]` wordt `- [x]` (en terug), meteen in het bestand zelf.
- Tik op de datum: opent de note in Obsidian.
- Pijl rechtsboven: meteen vernieuwen.
- Werkt vanzelf bij zodra het bestand op de telefoon verandert, en net na middernacht.

## Instellen
1. Open de app Dagtaken en kies de map van je vault (de map die Obsidian gebruikt).
2. Vul de map van de daily notes in (standaard `Daily note`) en het datumformaat (standaard `YYYY-MM-DD`).
3. Tik op "Opslaan en testen".
4. Voeg de widget toe: lang drukken op het startscherm > Widgets > Dagtaken.

## Bouwen
Elke push naar `main` bouwt via GitHub Actions een `Dagtaken.apk` en zet die bij de Releases.
Nieuwste versie: `https://github.com/<gebruiker>/<repo>/releases/latest/download/Dagtaken.apk`
