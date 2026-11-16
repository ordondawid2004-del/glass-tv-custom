# M3.2 – Glass-Abnahme vor dem ersten Gerätetest

Basis: M3.1 `3cc152d522e224f99edd33b4ebf5eb79f57a39d1`.
Lokaler Branch: `feature/m3-2-final-polish`. Keine Veröffentlichung oder Geräteaktion.

## Gezielte Korrekturen

- `Blur.init` validiert einmal mit einem kleinen Impulsbild, dass RenderScript tatsächlich
  verwischt. Ein nur kopierender oder fehlerhafter Backend fällt auf den bestehenden
  CPU-Blur zurück. Das behebt den nachgewiesenen Robolectric-No-op; die Glass-Flächen
  bleiben erhalten. Der Test läuft bei der vorhandenen Hintergrundvorbereitung außerhalb
  des Hauptthreads. Ein echter Fire-TV-GPU-Nachweis steht weiterhin aus.
- `HomeModel.launch` löst den PackageManager-Intent außerhalb des Hauptthreads auf.
  Während der asynchronen Übergabe werden doppelte direkte Startanforderungen ignoriert.
  Der vorhandene animierte AppTransition-Pfad bleibt bestehen.
- `TileArt` prüft den Speicher-Cache erneut unter dem bestehenden In-flight-Lock und
  registriert einen gemeinsamen Auftrag vor dessen Start. Keine zweite Cachearchitektur;
  vorhandene Speicher- und Disk-Grenzen bleiben bestehen.
- Der neutrale Artwork-Fallback enthält den tatsächlichen App-Namen auf maximal zwei
  Zeilen. Der vorhandene Development-Diskcache berücksichtigt die Beschriftung, damit
  umbenannte Apps keine alte Ersatzgrafik zeigen. Original-Banner/Icons bleiben unverändert.
- Ein bereits geöffnetes oder noch vorbereitetes identisches Overlay wird nicht gestapelt.
  Nach dem Schließen werden alle drei Aufnahmeverweise freigegeben. Ein Hintergrundwechsel
  nimmt das bereits sichtbare Menü nicht erneut in dessen eigene Textur auf, sondern
  verwendet den vorhandenen neuen Wallpaper-Blur als Fallback.
- Änderungen an reduzierter Bewegung beenden laufende Neigung/Wackelanimationen; die
  Schattenbewegung verwendet ebenfalls den reduzierten Übergang.
- Hero-Zustand wird auch bei einem Speicher-Cachetreffer wiederhergestellt; geänderte
  App-Einträge lösen die Grafikprüfung neu aus, statt dieselbe Paket-ID als unverändert zu behandeln.
- Info zeigt M3.2; die vertraglich geprüfte technische APK-Version bleibt unverändert.

## Lokale Testmatrix

| Bereich | Nachweis |
|---|---|
| HOME/Root/System/Updater-Isolation | DevelopmentIsolationTest, M0 mit SDK-Integration, finaler M1-Manifestprüfer |
| Dynamische Apps, Banner/Icon/Fallback, Nicht-Medien-Apps | DevelopmentUiTest, AppArtTest, TileVersionTest |
| Kacheln, Disk-/Memory-Cache, parallele Ladevorgänge | TileCacheTest, HeroCacheTest, BackdropSheetTest |
| Glass-Blur und Fallback | BlurBackendTest in beiden Varianten, echte UI-Renderings |
| Fokus, D-Pad, langes OK, Menü, Ordner, Sortieren, Zurück | DevelopmentUiTest, FolderRearrangeTest, MoveHintsTest |
| Normaler/reduzierter App-Start und Rückkehr, Fehlermeldung | DevelopmentUiTest, LaunchGateTest, LaunchNoticeTest |
| Suche, Texteingabe, keine Treffer, vergrößerte Schrift | DevelopmentUiTest, weitere bestehende Search-Tests |
| Einstellungen nach Activity-Neustart und echtem Store-Neuöffnen | DevelopmentUiTest, ConfigStoreFullDiskTest |
| Original-Kompatibilität | GlassReferenceTest mit geschütztem Application-Host; originale Sicherheits-Unit-Tests |
| Python-Prüfer und Sicherheitsgrenzen ihrer Auswertung | alle sechs vorhandenen Python-Testdateien, keine neue CI-Infrastruktur |

Die tatsächlichen Ergebnisse, Sollmengen, Logs/XMLs und Screenshot-Dateien stehen im
separaten Abschlussbericht. Diese Matrix behauptet allein keine bestandenen Tests.
Die gepflegte UI-Sollanzahl und das Quellinventar werden den Regressionen angepasst;
keine Pflichtprüfung, kein Filter, Größenlimit oder Workflow wird abgeschwächt.

## Messgrenzen

Der Test protokolliert die Hostdauer für 64 gleichzeitige Kachelanfragen und 1.000
Speicher-Cachetreffer sowie die tatsächliche Renderanzahl. Das ist kein kontrollierter
Fire-TV-Vorher-/Nachher-Vergleich und kein FPS-Nachweis. Die einmalige synchrone initiale
Konfigurationslesung bleibt wegen des bestehenden Erstbild-/Layoutvertrags erhalten;
ihr Hardwareeinfluss wird nicht als beseitigt ausgegeben. App-Liste, Artwork und
Hintergrundberechnung verwenden weiterhin die vorhandenen Hintergrund-Dispatcher.

Screenshots zeigen synthetische neutrale PackageManager-Apps. Teilweise sichtbare
nachfolgende Reihen sind Teil der ursprünglichen scrollbaren Glass-Anordnung und
werden zusammen mit ihrer Erreichbarkeit geprüft. Reale Package Visibility,
Bildschirmtastatur, Shader-/PixelCopy-Verhalten und Framezeiten benötigen den einen
später gesondert freizugebenden manuellen Fire-TV-Test. Releasebudget: unverändert
3.563.000 Bytes; die private Debug-APK erhält keine Produktionsfreigabe.
