# Abfuhrplan – Plugin für Kiosk Satellite

Zeigt die nächste Abfuhr von **Gelber, Schwarzer (Rest-), Blauer (Papier-) und Brauner (Bio-)Tonne** aus einem Home-Assistant-Abfallkalender als **eigene Karte auf dem Native Dashboard** von Kiosk Satellite. Jede Tonne erscheint als gezeichnete Mülltonne in ihrer Farbe, mit „Heute“, „Morgen“ oder „in 8 Tagen“ und dem Datum.

- **Dashboard-Karte „Abfuhr“:** als Kacheln nebeneinander oder als Liste, passt sich dem Skin des Native Dashboards an
- **Zusätzlich als Panel:** dieselbe Anzeige lässt sich per Geste, Drawer oder Link über jedem Dashboard einblenden
- **Nur Tonnen:** Termine werden über Stichworte im Titel den Tonnen zugeordnet. Alles andere im Kalender (Schadstoffmobil, Feiertage …) wird ignoriert.
- **Hervorhebung:** Abfuhren heute und morgen sind farbig hinterlegt
- **Erinnerung (optional):** Das Panel öffnet sich am Abend vor einer Abfuhr einmal von selbst (ab einer wählbaren Uhrzeit)
- **Sensoren für Home Assistant** (über ESPHome): „Nächste Abfuhr“, „Morgen abgeholt“, „Abfuhr morgen“ (an/aus) und „Tage bis …“ pro Tonne
- **Tonnen einzeln wählbar:** Pro Tonne ein Schalter „Anzeigen“. Ausgeschaltete Tonnen erscheinen weder auf der Karte noch im Panel, bei der Erinnerung oder in den Sensoren.
- **Anpassbar:** Name, Stichworte und Farbe jeder Tonne

## Voraussetzungen

- Kiosk Satellite **2026.12.3** oder neuer (Native-Dashboard-Karten), mit eingerichteter Home-Assistant-Verbindung
- Eine **Kalender-Entität** mit den Abfuhrterminen, zum Beispiel aus
  - [Waste Collection Schedule](https://github.com/mampfes/hacs_waste_collection_schedule) (HACS; legt eine `calendar.*`-Entität an),
  - der ICS-Datei deines Entsorgers über die Integration *Remote Calendar* oder *Local Calendar*,
  - oder einem Google-/CalDAV-Kalender.

Das Plugin liest die Termine über die Aktion `calendar.get_events`. Sensoren wie `sensor.gelbe_tonne` werden nicht gelesen.

## Stichworte

Ein Termin gehört zu einer Tonne, wenn sein Titel eines der Stichworte enthält. Groß- und Kleinschreibung spielen keine Rolle. Die Stichworte werden durch Kommas getrennt. Voreingestellt sind:

| Tonne | Standard-Stichworte |
| --- | --- |
| Gelbe Tonne | Gelbe Tonne, Gelber Sack, Wertstoff, Verpackung, Leichtverpackung, LVP |
| Restmüll | Restmüll, Restabfall, Hausmüll, Schwarze Tonne, Graue Tonne |
| Papier | Papier, Pappe, Altpapier, Blaue Tonne, PPK |
| Biotonne | Bio, Braune Tonne, Grüne Tonne |

Ein Termin wie „Restmüll + Papier“ zählt für beide Tonnen. Ist bei einer Tonne „Anzeigen“ aus, werden ihre Termine ignoriert. Zeigen Karte oder Panel „Keine Abfuhr gefunden“, passen die Stichworte nicht zu den Termintiteln in deinem Kalender.

## Installieren

Jeder Push auf `main` baut das Plugin mit GitHub Actions. Gibt es für die Version im Manifest noch kein Release, veröffentlicht der Workflow es selbst (z. B. `v1.0.0`) und hängt die installierbare ZIP-Datei an.

- **Aus dem Repository:** Im Plugin Manager von Kiosk Satellite dieses Repository angeben. So bekommst du auch Updates.
- **Als ZIP:** Unter *Releases* die Datei `waste-schedule-<version>.zip` herunterladen und über **Plugin Manager → Developer Tools → Install from ZIP** installieren. Achtung: Die automatisch angebotene „Source code (zip)“ ist **nicht** das Plugin.

Danach das Plugin aktivieren und unter **Kalender** den Abfallkalender wählen.

Für eine neue Version `version` in `kiosk-satellite-plugin.json` erhöhen und pushen.

Lokal bauen: `python3 tools/fetch_sdk.py` holt SDK und Build-Werkzeuge, danach `python3 tools/test.py` und `python3 tools/build.py` (braucht JDK 17+ und ein Android SDK mit `ANDROID_HOME`).

## Karte aufs Native Dashboard legen

1. Native Dashboard bearbeiten und **Karte hinzufügen** wählen.
2. Unter *Information* die Karte **Abfuhr** wählen. Sie startet über die volle Breite und 4 Reihen hoch.
3. In den Karteneinstellungen *Darstellung* (Kacheln oder Liste), *Überschrift* und *Kopfzeile anzeigen* wählen.

Die Karte zeigt immer den Kalender und die Tonnen aus den Plugin-Einstellungen. Ist das Plugin aus, zeigt Kiosk Satellite an ihrer Stelle nur den Kartentyp, bis es wieder läuft.

## Panel öffnen

Aktionen: **Abfuhrplan ein- oder ausblenden**, **anzeigen**, **ausblenden** und **neu laden**. Du kannst sie per Geste, über den Drawer, über einen ESPHome-Button in Home Assistant oder als Dashboard-Link auslösen:

```text
ks://plugin/waste-schedule/toggle
```

Schließen per ✕, Zurück-Taste oder Tippen neben das Panel.

## Einstellungen

| Gruppe | Einstellung | Standard |
| --- | --- | --- |
| Kalender | Abfallkalender, Vorausschau, Aktualisieren alle | –, 28 Tage, 60 min |
| Gelbe Tonne / Restmüll / Papier / Biotonne | Anzeigen, Name, Stichworte, Farbe | an, siehe oben |
| Panel | Überschrift, Darstellung, Position, Breite, Größe | Abfuhrplan, Kacheln, Unten, 600 dp, 100 % |
| Panel | Tonnen ohne Termin ausblenden, Auch über KS-Seiten anzeigen, Beim Start anzeigen | an, aus, aus |
| Erinnerung | Am Vortag automatisch einblenden, Ab | aus, 18 Uhr |

Die Erinnerung öffnet das Panel über dem Dashboard. Läuft gerade der Bildschirmschoner, siehst du das Panel, sobald er endet.

## Aufbau

```text
kiosk-satellite-plugin.json        Manifest
src/wasteschedule/
  WasteSchedulePlugin.java         Lebenszyklus, Abfrage, Aktualisierung, Erinnerung, Sensoren
  Pickups.java                     Stichwort-Zuordnung und nächste Abfuhr je Tonne
  Agenda.java                      Antwort von calendar.get_events lesen (wie bei „Kommende Termine“)
  BinIcon.java                     Die gezeichnete Mülltonne
  WastePanel.java                  Das Overlay (Kacheln oder Liste)
  Snapshot.java                    Inhalt von Karte und Panel
assets/cards/bins.json             Vorlage der Dashboard-Karte (Tonnen als Vektorgrafik)
tests/                             Tests ohne Gerät
tools/fetch_sdk.py                 Holt SDK und Build-Werkzeuge (festgelegter Stand)
tools/test.py                      Führt die Tests aus
```

## Lizenz

Das Plugin steht unter der GPL-3.0 (siehe `LICENSE`). SDK und Build-Werkzeuge holt `tools/fetch_sdk.py` beim Bauen aus [jxlarrea/kiosk-satellite-plugins](https://github.com/jxlarrea/kiosk-satellite-plugins) (Apache-2.0).
