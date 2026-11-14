# M3.1 – Glass Restoration

Ausgangspunkt: M3 `15401dbf71f759dc0e0359993612cf6c678b6fec`, auf eigenem lokalem
Branch `feature/m3-1-glass-restoration`. M2 und M3 bleiben separate unveränderte Arbeitsbäume.

## Produktpfad

`MainActivity` verwendet wieder den vollständigen `HomeScreen`: Glass-Backdrop,
StatusPill, HomeList, DockTray, GridHost/TrayHost, AppCell, FolderView und vorhandene
Fokus-/Übergangslogik. Der frühe Development-Rücksprung zu `PremiumHome` entfällt.
Kein dritter HomeScreen, kein neuer App-Katalog und kein zweiter Bildcache.

Die M3-Oberfläche und Szenendecoder liegen ausschließlich in `testDevelopment`,
die unveränderten lizenzierten JPEGs unter `test/resources/m3-scenes`.
Sie erzeugen einen ausdrücklich historischen Vergleich. Weder diese Klassen noch
Landschaftsassets gehören zur APK. Die alte Einstellung `homeScene` bleibt zur
verlustfreien Konfigurationskompatibilität gespeichert, hat aber keinen UI-Einstieg
und keinen Effekt im produktiven HomeScreen. Eine spätere Integration der Szenen
müsste über Glass' vorhandenen WallpaperLoader erfolgen.

## Erhalten und korrigiert

Deutsche Menütexte, lokale App-Suche, Ordner, Sortierung, Ausblenden/Wiederherstellen,
PackageManager-Banner vor deklariertem Icon vor neutraler Ersatzkachel und die klare
Fokuskontur bleiben bestehen. Auch App-Hero-Grafiken respektieren diese Fallbackkette;
der ursprüngliche Amazon-Artwork-/Root-Pfad wird in Development nicht aufgerufen.
Die Original-Variante behält ihre bisherigen Artwork-Regeln.

Glasflächen verwenden wieder den vorhandenen Glass-Renderer statt der pauschalen
M3-Vollflächen. Einstellungen nutzen die vorhandene SettingsPage mit ihrer lesbaren,
getönten Fläche. Darin liegen ausschließlich private Development-Optionen: Theme,
Glass-Farbhintergründe/App-Grafik, Uhrformat, Bewegung, Transparenz, Textgröße,
Wiederherstellen und Info. Keine funktionslosen Szenen-Vorschauen.

Die Anwendungsliste entsteht aus zugänglichen LEANBACK_LAUNCHER- und LAUNCHER-
Aktivitäten. Es gibt keinen Streaming-Filter. Das Testpaket ergänzt eigens eine
unbekannte Nicht-Medien-App, um Erkennung, Suche und Start unabhängig von den
vorgegebenen TV-Harness-Paketen zu prüfen. Package Visibility bleibt unverändert.

## Sicherheitsgrenzen und Nachweise

Application ID, Manifest, RuntimeSafety, Prozessgrenze, Overlay-Allowlist,
Signierung, Größenlimit und gesperrte Workflows bleiben unverändert.
Die normalen Root-/HOME-/Update-Startpfade bleiben gesperrt. Ein wieder sichtbarer
Glass-HomeScreen ist keine Erlaubnis für Systemintegration.

Die lokale Durchführung, exakten Testzahlen, frühere Fehlschläge, APK-Prüfung und
Software-Renderer-Grenzen werden im separaten M3.1-Prüfbericht festgehalten.
Screenshots sind echte Compose-Renderings mit neutralen simulierten installierten
Apps. Sie belegen keine Gerätegeschwindigkeit oder tatsächliche Fire-TV-App-Liste.
