# NutriCheck (Barrierefreie Ernährungs-App für Android)

**NutriCheck** ist eine 100 % kostenlose, lokale und **vollständig TalkBack-barrierefreie** Android-App zum ehrlichen Tracken von Ernährung, Kalorien, Ballaststoffen, Makronährstoffen, Vitaminen, Mineralstoffen und Wasser.

## Funktionen

- **Mahlzeiten-Tracking:** Frühstück, Mittagessen, Abendbrot, Snacks & Wasser-Tracker – jederzeit bearbeitbar.
- **Zutaten-basiert statt pauschaler Gerichtsnamen:** Jedes Gericht wird aus seinen tatsächlichen Zutaten und Mengen berechnet (z. B. *Vollkornnudeln + Gemüse* vs. *weiße Nudeln + Brühe*).
- **Anti-Austricks- & Plausibilitäts-Schutz:** Ein einfaches Umbenennen (z. B. *Nudelsuppe → Nudeleintopf*) ändert keine Nährwerte. Unrealistische Fantasiewerte bei eigenen Lebensmitteln werden mathematisch geprüft und blockiert.
- **Einfacher 1-Tipp-Zutaten-Assistent:** Nach einem Foto (kostenlose On-Device ML Kit Erkennung, optional kostenloser Gemini Free-Tier-Key) oder direkt per Auswahl fragt die App kurz und einfach mit großen Chips die entscheidenden Zutaten ab, statt blind zu raten.
- **Kostenloser Barcode-Scanner:** CameraX + Google ML Kit + offene **Open Food Facts API** (inkl. barrierefreier manueller EAN-Eingabe).
- **Optimal-Check (16 Nährstoffe + Wasser):** DGE-orientierte Zielwerte mit Ampel-Bewertung (Optimal / Etwas niedrig / Zu niedrig), Score und konkreten Tipps.
- **Tag-, Wochen- & Monatsansicht:** Balkendiagramme mit vollständiger TalkBack-Vorlesefunktion und antippbarem Monatskalender.
- **Barrierefrei für blinde & sehbehinderte Menschen:** Optimiert für TalkBack mit klaren deutschen `contentDescription`s, `heading()`-Struktur, `LiveRegion`-Ansagen, hohen Kontrasten und 48dp-Tippflächen.
- **100 % lokal & kostenlos:** Alle Daten bleiben in der lokalen Room-Datenbank auf dem Gerät, inkl. JSON-Backup-Export.

## Bauen

```bash
./gradlew testDebugUnitTest assembleDebug
```
