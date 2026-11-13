# M3: Premium Home

M3 entwickelt die native Kotlin-/Compose-Oberfläche der isolierten Development-App weiter.
Basis: M2 `f606703df3ab606a210322e9b80f6a7d35c22d06`.

## Bedienung

Die Startseite zeigt Uhr, Datum und eine vollständig sichtbare Favoritenreihe (sechs Apps, unter 760 dp vier; alle Favoriten bleiben in der App-Übersicht erreichbar). Suche und
Einstellungen stehen oben rechts. **Alle Apps** öffnet die vollständige Übersicht mit Ordnern.
OK startet eine App; langes OK oder die Menütaste öffnen das bestehende App-Menü.
„Startseite bearbeiten“ aktiviert die Sortierung per Pfeiltasten, OK oder Zurück beendet sie.
„Verschieben nach …“ verschiebt Apps zwischen Dock, Übersicht und Ordnern.
Zurück schließt zuerst Dialoge, dann die App-Übersicht; auf der Startseite beendet es nur diese Activity.
Die Home-Taste wird nicht übernommen.

Einstellungen enthalten Darstellung, Szenenwahl mit Vorschau, 12-/24-Stunden-Uhr, Animationen,
Transparenz, Textgröße und Wiederherstellung ausgeblendeter Apps. Technische Informationen stehen
unter **Info über TV Home**. Die technische APK-Version bleibt gemäß M1-Vertrag `0.3.0-m1-dev`.

## Szenen und Rechte

Die unveränderten Dateien `scene-dawn.jpg`, `scene-golden.jpg`, `scene-night.jpg` aus
[Seagey/couch-tv](https://github.com/Seagey/couch-tv/tree/fcb0015feda2cad54a675ef82cca0d5ae262e253/tv-home/web/backgrounds)
werden als `dawn.jpg`, `golden.jpg`, `night.jpg` eingebunden. Die
[Quellenbedingungen](https://github.com/Seagey/couch-tv/blob/fcb0015feda2cad54a675ef82cca0d5ae262e253/tv-home/web/backgrounds/CREDITS.md)
sagen ausdrücklich: ausschließlich aus Text generierte Szenen, keine realen Orte, „Use them however you like“.
Die ebenfalls überprüfte MIT-Lizenz (Copyright 2026 Seagey) liegt unter
`app/src/development/assets/scenes/LICENSE-couch-tv.txt` auch in der APK.
`SOURCES.json` enthält Commit, ursprüngliche Git-Blob-Hashes, SHA-256 und Dateigrößen.
Keine Wikimedia-Fotos, fremden Streaminglogos oder Couch-TV-Programmteile wurden übernommen.

Automatik nutzt lokale Systemzeit: Morgen 06:00–15:59, Abend 16:00–20:59,
Nacht 21:00–05:59. Manuelle Auswahl bleibt in der privaten LauncherConfig gespeichert.
Unbekannte Werte werden wie Automatik behandelt. Die Uhr aktualisiert sich minutengenau
nur bei RESUMED und liest beim Wiederaufnehmen Zeit und Zeitzone neu.
Das deutsche Datum ist unabhängig von der Systemsprache.

## Architektur und Ressourcen

`PremiumHome` wird ausschließlich bei `RuntimeSafety.isolated` verwendet. Es verwendet weiterhin
HomeModel, AppRepository, TileArt/TileDiskCache, AppCell, FolderCell, FocusTile und die geprüfte
Overlay-Positivliste. Original-Home behält seine bisherige Implementierung.
Keine WebView, neuen Bibliotheken, Dienste, Systemberechtigungen oder Netzwerkquellen.

Szenen: drei lokale JPEGs, jeweils 1920×1080. Ein serieller Decoder, kein Vollbild-Cache aller Szenen.
Die Bildabmessungen werden vor der großen Dekodierung geprüft. Ein ARGB-Bild benötigt höchstens 8.294.400 Byte. Kleine Vorschauen werden mit Sample-Faktor 8
(240×135, 129.600 Byte) geladen. Die größere Einzelvorschau nutzt Faktor 2 (960×540, 2.073.600 Byte). Szenenwechsel blenden über einen lokalen Farbverlauf,
reduzierte Bewegung schaltet diese Animation ab. Bei inaktiver Activity wird die Referenz
auf das große Bild freigegeben; die tatsächliche Speicherfreigabe erfolgt durch Android/GC.
Dekodierfehler zeigen den Farbverlauf. Kein permanenter Szenenwechsel und keine Live-Blur-Pflicht.
Die optionale Tiefenmaskierung wurde bewusst nicht umgesetzt.

Development-Artwork nutzt den vorhandenen begrenzten 8-MiB-Speichercache und Datenträgercache.
Priorität: echtes Activity-/Application-Banner, dann tatsächlich deklarierte Icons, dann neutrale Kachel.
Ein separater Cache-Schlüssel verhindert die Wiederverwendung alter M2-Ersatzgrafiken.
Logos werden proportional eingepasst, nicht verzerrt oder abgeschnitten. Die Original-Variante
behält ihre vorhandenen individuell gestalteten Kacheln.

Panels verdecken Uhr und Dock; ihre kontrastreichen Flächen benötigen keine Bildschirmaufnahme.
Sortierhinweise besitzen eigenen Platz außerhalb der Kacheln. Die App-Übersicht scrollt getrennt.
Texteingabe berücksichtigt IME-Innenabstände. Ein Test verkleinert das verfügbare Fenster auf 240 dp Höhe; die echte Systemtastatur wird in Robolectric nicht gerendert.
Die native Softwaredarstellung ist kein Beleg für Fire-TV-GPU-Effekte, DRM, 4K oder 60 fps.

## Prüfung und private APK

Der separate M3-Prüfbericht enthält die tatsächlich ausgeführten Läufe einschließlich früherer
Fehler, Zahlen, Screenshotdateien und APK-Hashes. Die gerätefreien Renderings verwenden neutrale,
lokal erzeugte Testgrafiken und synthetische Apps, keine vermeintlich echten Markenlogos.
M0-/M1-Sicherheitsprüfer, Development-ID, Signierung und Manifestgrenzen bleiben erhalten.
Releasebudget und gesperrte CI-Jobs/Uploads bleiben unverändert. Eine größere Debug-APK ist
nur ein privates Testartefakt, keine Release- oder vollständige CI-Freigabe.
