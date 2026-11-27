# NutriCheck v2.0.0 (Barrierefreie Ernährungs-App für Android)

**NutriCheck** ist eine 100 % kostenlose, lokale und **vollständig TalkBack-barrierefreie** Android-App zum ehrlichen Tracken von Ernährung, Kalorien, Ballaststoffen, Makronährstoffen, Vitaminen (inkl. Folat), Mineralstoffen und Wasser.

## Highlights in Version 2.0.0

- **Essen in einfacher Sprache & per Spracheingabe (Mikrofon):** Sag oder schreib einfach, was du gegessen hast (z. B. *„2 Scheiben Brot mit Käse“* oder *„1 Teller Nudelsuppe mit Karotten“*). Die App erkennt Zutaten, Mengen und Tageszeit offline selbst und stellt bei Unklarheiten kurze, vorlesbare 1-Tipp-Rückfragen.
- **Über 240 deutsche Offline-Grundzutaten:** Realistische, vollständige Nährwerte (inkl. Ballaststoffe, Zucker, Salz, gesättigte Fette, Vitamin C, D, B12, Folat, Eisen, Calcium, Magnesium, Kalium) – 100 % offline verfügbar.
- **1-Tipp-Zutaten-Assistent (14 Alltagsgerichte):** Suppe, Eintopf, Cremesuppe, Pasta, Pfannengericht/Curry, Auflauf/Gratin, Pizza/Flammkuchen, Wrap/Döner, Brotzeit, Haferbrei/Smoothie, Müsli/Quark, Salat/Bowl, Reis-/Kartoffelgericht & Snacks – fragt gezielt nach Vollkorn, Öl/Butter/Sahne, Käse & Gemüse.
- **Eigene Rezepte & Lieblingsmahlzeiten:** Eigene Gerichte (z. B. *Meine Gemüsenudelsuppe – 4 Portionen*) speichern und später mit 1 Tipp als ½, 1, 1½ oder 2 Portionen eintragen.
- **Letzte Mahlzeit kopieren:** Gleiches Frühstück oder Mittagessen mit 1 Tipp übernehmen und bei Bedarf anpassen.
- **Foto-Erkennung & Barcode-Scanner auf Profi-Niveau:**
  - Kostenlose On-Device ML Kit Foto-Erkennung mit umfangreichem Englisch→Deutsch-Lebensmittel-Mapping + direkter Zutaten-Auswahl.
  - Optionaler kostenloser Gemini Free-Tier-Modus mit strukturiertem JSON-Format (erkannte Zutaten + 1-Tipp-Rückfragen).
  - Barcode-Scanner (Open Food Facts) mit **Signalton + Vibration**, sofortiger TalkBack-Ansage und freundlicher Nachfrage zum Ergänzen fehlender Ballaststoffe von der Packung.
- **Stärkerer Anti-Austricks- & Plausibilitäts-Schutz:** Umbenennen ändert keine Nährwerte; unrealistische Portionsgrößen (z. B. > 80 g Leinsamen, > 100 g Öl), Fantasiewerte und doppelte Einträge werden erkannt; transparente **„Ehrlichkeit & Genauigkeit“**-Anzeige.
- **Smarter Optimal-Coach (17 Nährstoffe + Wasser):**
  - Automatische Lebensmittel-Vorschläge mit konkreten Gramm-Angaben aus der lokalen Datenbank für fehlende Nährstoffe.
  - Großer Button **„Tagesstatus vorlesen“** (deutsche Sprachausgabe per Android TextToSpeech).
  - Wochen- & Monats-Coach mit **Vergleich zur Vorwoche/zum Vormonat** (Trendpfeile + Text), **Muster-Erkennung** und **Nährstoff-Filterung** (Kalorien, Ballaststoffe, Eiweiß, Zucker, Salz, Wasser).
- **Maximale Barrierefreiheit (TalkBack / Blinde & Sehbehinderte):** `contentDescription`, `stateDescription`, `heading()`, `LiveRegion`, mindestens 48dp Tippflächen, 200 %-Schriftgrößen-Unterstützung, **Extra hoher Kontrast** & **Einfache Sprache / Kurze Ansagen**.
- **Lokales Backup (Export & Import) + Arzt-CSV-Export:** Sicheres JSON-Backup speichern & wiederherstellen (Storage Access Framework) plus Excel/LibreOffice-kompatibler CSV-Export für Arzt oder Ernährungsberatung.

## Bauen & Testen

```bash
./gradlew testDebugUnitTest assembleDebug
```
