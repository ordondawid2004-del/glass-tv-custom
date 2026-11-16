# M3.2 – Glass Final Polish

Geprüfter Produktcommit: `16a6587c4541d8569ac9ab7b741d4dfd62998d62`. Diese Review-Dokumentation ändert keinen Produkt- oder Prüfcode. Historische Tests/Build vom 15.11.2026, abschließende APK-Prüfung vom 16.11.2026; in diesem Review-Auftrag **nicht erneut ausgeführt**. Herkunft und genaue Befehle: [test-results.json](test-results.json).

## Änderungen und Nutzen

Originaler Glass-HomeScreen bleibt Standard; PremiumHome ist nur historischer Testcode und nicht in der APK. Ein einmaliger RenderScript-Funktionstest erkennt wirkungslose Blur-Backends und nutzt den bestehenden CPU-Fallback. Damit verschwinden die nachgewiesenen pixeligen Überlagerungen im lokalen Suchpanel. Kein pauschales Entfernen der Glass-Effekte.

Intent-Auflösung und Wiederaufnahmeprüfung liegen beim direkten App-Start außerhalb des UI-Threads; parallele direkte Startanforderungen werden abgefangen. Der vorhandene Kachelcache teilt laufende Ladeaufträge zuverlässig. Identische Menüs werden während der Aufnahme nicht doppelt gestapelt; Aufnahmeverweise werden nach dem Schließen freigegeben. Hintergrundwechsel erfassen keine sichtbaren Menüs erneut. Hero-Zustand bleibt nach Activity-Neustart auch bei Cachetreffern erhalten. Reduzierte Bewegung stoppt Kippen/Wackeln und verkürzt den Schattenübergang. Neutrale Ersatzgrafiken enthalten den App-Namen; Namensänderungen invalidieren den Development-Diskcache.

Hostmessung: 64 konkurrierende Kachelanfragen, genau ein Renderauftrag, 85,1 ms; 1.000 Speicherzugriffe zusammen 18,5 ms. Kein kontrollierter Vorher-/Nachher-Vergleich, kein Fire-TV- oder FPS-Nachweis.

## Historische Abnahme

216 JVM-Fälle (175 Development, 41 Original) und alle 223 Python-Fälle: jeweils 0 Fehler, Fehlschläge oder Skips. Python: M0 37 einschließlich 12 SDK-Integrationsfällen, Größenprofil 19, CI 56, Größen-Gate 40, Profilvergleich 60, Manifest 11. Nicht die gesamte Upstream-JVM-Suite. 50 Development-UI-Fälle enthalten vier historische Vergleichsfälle. Geschützter Original-Testhost, kein privilegierter Original-Startup.

Development-Build erfolgreich; M0 Development und finaler M1-Manifestprüfer bestanden. Lint: 0 Fehler/fatale Befunde, 237 Warnungen, 22 Hinweise; fünf zusätzliche UseKtx-Stilempfehlungen gegenüber M3.1. Zwei neue ungenutzte Unit-Ausdrücke im Testcode bleiben als harmlose Compilerwarnungen. Frühere Zwischenläufe hatten einen Testimport-/Kompilierfehler sowie Synchronisations-, Infoerwartungs-, Hero-Timeout- und Back-Dispatcher-Testfehler; sie wurden vor dem finalen erfolgreichen Lauf korrigiert. Keine Fehler als Skips kaschiert.

32 echte Renderings wurden lokal geprüft; sechs unveränderte Beispiele unten. Teilweise sichtbare nächste Reihen sind originaler Scroll-Hinweis; D-Pad-Erreichbarkeit ist getestet. **Alle Beispiel-App-Grafiken sind synthetische neutrale Fixtures**, keine auf dem Fire TV erkannten Apps.

## APK und Sicherheit

Name: TV Home – Entwicklung. ID: `io.github.ordondawid2004del.tvhome.dev`. Version `0.3.0-m1-dev`, Code `458984`, Größe **20294989 Bytes**.

SHA-256: `f55e6225d23b26585370ee9ce622f48e68cea151d5a5e156389730d953575a44`.

Entwicklungszertifikat SHA-256: `6c3ac4ffc476b2749fcb135f5965c4ca03a3f1dc7ecda4e66c3a565719edcbdc`; Signatur erfolgreich gegen unabhängig ermittelten Pin geprüft. Keine HOME-Kategorie, keine neue privilegierte Funktion, keine Selbstupdates oder Installation. APK und private Schlüssel werden nicht veröffentlicht.

Releasebudget unverändert 3.563.000 Bytes, Überschreitung 16.731.989 Bytes. Größenprüfung und M0-Produktionsprüfung lehnen erwartungsgemäß ab. **Lokales Qualitäts-Gate bestanden**, keine Produktions-, vollständige Pipeline-, Actions- oder Fire-OS-Freigabe.

## Offene Fragen und nächster Gerätetest

Fire-OS-Paket-Sichtbarkeit, Streaming/DRM, echte Tastatur, GPU/PixelCopy, Kaltstart, Speicher und Framezeiten brauchen Hardware. Initiale synchrone Konfigurationslesung bleibt erhalten. CPU-Blur ist kein Geschwindigkeitsnachweis. Historische Lint-Warnungen und Größenüberschreitung bleiben offen.

Ein einziger später separat freizugebender manueller Test: parallel als normale App starten, D-Pad/OK/langes OK/Zurück, Suche, Ordner/Sortieren, Streaming- und Nicht-Medien-App samt Rückkehr sowie Einstellungen nach Neustart prüfen. Bei Absturz/Fokusfalle abbrechen. Glass, Home on Fire und Home-Zuordnung unverändert lassen. Hier keine Geräteaktion.

## Aktuelle Review-Vorbereitung

849 Quelldateien stimmen mit den historischen Buildhashes überein. Die sechs Bilddateien sind bytegleich mit den gesichteten Renderings. Nur Review-Dokumentation ergänzt; keine neuen Produkt-Tests oder Builds. Der zusätzliche Verlauf enthält M2/M3/M3.1/M3.2; drei kleine historische JPEG-Testressourcen bleiben erhalten. Keine APKs, Caches oder Rohlogs in dieser Ablage. Private Rohbelege sind nur über ihre Hashes referenziert.

Workflowprüfung: vorbereiteter Stand identisch zum Remote-Foundation-Workflow. Build-Pushfilter nur master/feature/m1-isolated-development und v*-Tags; Review-Branch passt nicht. Referenzworkflow nur workflow_dispatch, Referenz-/Vertragsjobs und APK-Upload weiterhin explizit gesperrt. Remote-master besitzt noch den älteren master/v*-Workflow. Kein PR/Tag/Dispatch vorgesehen; kein Actions-Start durch diesen Branch-Push erwartet. Externe GitHub-Apps/Webhooks sind durch Workflowdateien allein nicht vollständig beweisbar; keine Settings verändert.

## Renderings

![startseite-dunkel.png – synthetische App-Grafiken](screenshots/startseite-dunkel.png)

![startseite-hell.png – synthetische App-Grafiken](screenshots/startseite-hell.png)

![app-fokus.png – synthetische App-Grafiken](screenshots/app-fokus.png)

![app-suche.png – synthetische App-Grafiken](screenshots/app-suche.png)

![einstellungen.png – synthetische App-Grafiken](screenshots/einstellungen.png)

![app-hero.png – synthetische App-Grafiken](screenshots/app-hero.png)
