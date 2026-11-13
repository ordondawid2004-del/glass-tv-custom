# M2: Deutsche Development-Vorschau

M2 baut auf `860c7244c99fdb0673e1eba3faacbd1f421bc6de` auf. Es bleibt eine
manuell startbare App: `io.github.ordondawid2004del.tvhome.dev`, Anzeigename
„TV Home – Entwicklung“. Dies ist keine Produktions-, CI- oder Fire-OS-Freigabe.

## Oberfläche und Sprache

Die Startansicht, App-Kontextmenüs, Verschieben und Ausblenden, Ordnerverwaltung,
Texteingabe, Bestätigungen, lokale App-Suche und Development-Einstellungen sind
deutsch. App-Namen stammen unverändert vom jeweiligen installierten Paket.
Menüs, Tastenhinweise, Pane-Titel und Optionsbeschreibungen sind ebenfalls
lokalisiert. Die Startfehler-Meldung benennt die betroffene App auf Deutsch.

Die Schlüssel stehen in `main/res/values/tv_home_strings.xml`; englische
Standardwerte erhalten die bisherigen Originaltexte. Das gleichnamige
Ressourcen-Overlay unter `development/res/values` liefert die deutschen Werte
auch bei englischer Gerätesprache. Weitere Sprachen können später über
qualifizierte Development-Ressourcen ergänzt werden. Keine globale Ersetzung
von App-Namen oder Übersetzungsschicht anhand sichtbarer Textfragmente.

Die Vorschau nutzt die vorhandene Inter-Typografie, Glasflächen, vorberechneten
Hintergründe, App-Kacheln und Fokus-/Übergangsanimationen. Neu sind eine ruhige
Begrüßung mit klarer Hierarchie, sichtbarer Entwicklungsstatus und deutsche
Bedienhinweise. Keine neuen Grafikbibliotheken, proprietären Assets oder
zusätzlichen Effekte pro Animationsframe.

Frische Development-Daten verwenden einen lokalen Polarlicht-Hintergrund,
24-Stunden-Zeit und abgeschaltete Filmfeeds. Vorhandene Einstellungen bleiben
erhalten. Die Originalvariante behält ihre bisherigen Vorgaben. Die
Development-Einstellungen erlauben Hell/Dunkel, normale/reduzierte Bewegung,
reduzierte Transparenz, größere Schrift und jeweils zwei lokale Hintergründe.

## Bedienung und Grenzen

- Pfeiltasten bewegen den Fokus; OK startet die ausgewählte App. Menü oder
  gehaltenes OK öffnet das App-Menü. App-Kacheln behalten vorhandene Start- und
  Wiederaufnahmelogik ohne privilegierte Task-Steuerung.
- Die eigene Einstellungen-Kachel und die Statuskapsel öffnen ausschließlich
  die Development-Einstellungen. Bei vollständig ausgeblendeten Apps erhält
  diese Kachel den anfänglichen Fokus, damit Wiederherstellen erreichbar bleibt.
- Hoch aus der Favoritenleiste führt zur Statusleiste; links davon liegt die
  Suche. Diese durchsucht ausschließlich sichtbare installierte Apps lokal.
  Suchbegriffe werden nicht an Filmkataloge gesendet. Die Bildschirmtastatur
  bestätigt eine Eingabe mit „Fertig“.
- Zurück schließt den obersten Dialog bzw. beendet Verschieben. Auf der
  Startseite führt es gegebenenfalls zunächst zur oberen Reihe und fordert
  danach das Schließen dieser Activity an. Home wird nicht umgebogen. Eine
  Rückkehr aus einer Fremd-App hängt von deren eigenem Zurück-Verhalten ab;
  TV Home erzwingt sie nicht.
- Root, HOME-Übernahme, privilegierte Dienste, Updates, Installation,
  Deinstallation, Backup/Import und gesperrte Integrationen bleiben deaktiviert.
  Die Manifest-/Signaturprüfer und bestehenden Upload-/Referenz-/Contract-Sperren
  werden nicht gelockert.

Die technische Versionskennung bleibt `0.3.0-m1-dev`, damit der vorhandene
M1-Identitätsvertrag unverändert bleibt; die Oberfläche kennzeichnet den
Produktstand ausdrücklich als M2-Vorschau. Der versionCode folgt weiterhin der
bestehenden Minutenregel. Eine spätere Bereinigung der Versionskonvention ist
kein Bestandteil dieses UI-Sprints.

## Gerätefreie Prüfung

`DevelopmentUiTest` enthält 13 reale Compose-/Robolectric-Testfälle mit
simulierten Apps und einer Prozess-Tripwire. Sie prüfen deutsche Texte bei
englischer Systemsprache, D-Pad, genau einen App-Start, Wiederaufnahme,
Darstellungseinstellungen, Ordner, Ausblenden/Wiederherstellen, leere Startseite,
Suche einschließlich Texteingabe, Zurück und tatsächliche Startfehler-Meldungen.
Robolectric bestätigt die Activity-`finish()`-Anforderung, keine vollständige
Fire-OS-Lebenszyklusfolge. Die angepasste JVM-Inventur hält dieselben Filter und
Gruppen bei; der erwartete Development-Bestand wächst von 91 auf 103 Fälle,
Original bleibt bei 27. Nur Testanzahl und geprüfte Quellfakten werden gepflegt.

```bash
./gradlew :app:testDevelopmentDebugUnitTest \
  --tests dev.glasslauncher.home.DevelopmentUiTest --console=plain
```

Mit `TVHOME_PREVIEW_SCREENSHOTS=/absoluter/privater/ausgabeordner` können die
Testfälle echte Robolectric-Renderings exportieren. Sie zeigen simulierte Apps,
keinen Fire TV. Eingecheckte Screenshot-Baselines werden nicht aufgezeichnet
oder ersetzt. Ein 1080p-Rendering beweist weder 4K-Darstellung noch GPU-Leistung.

Nach erfolgreicher relevanter Prüfung wird ausschließlich
`:app:assembleDevelopmentDebug` gebaut. APK und Laufberichte bleiben außerhalb
des Repositories. M0 prüft Development-ID und den unabhängig aus dem bestehenden
Development-Keystore gelesenen Zertifikatspin; der unveränderte M1-Prüfer prüft
das fertige Manifest. Produktionsmodus muss die Debug-APK ablehnen. Das
Releasebudget von 3.563.000 Bytes bleibt unverändert und wird separat mit seinem
tatsächlichen Ergebnis ausgewiesen. Eine private Vorschau ist keine Uploadfreigabe.

## Nächster begrenzter Schritt

Nach Prüfung der privaten APK und ihrer Hash-/Zertifikatsangaben: einen separat
freigegebenen manuellen Paralleltest auf dem eigenen Fire TV vorbereiten und
durchführen. Dabei ausschließlich die Development-App verwenden und Start,
D-Pad, Zurück, Einstellungen sowie ausgewählte installierte Streaming-Apps
beobachten. Bestehendes Glass, Home on Fire, Home-Zuordnung und Amazon-Launcher
unverändert lassen. Dieser Gerätetest wurde im M2-Sprint nicht durchgeführt.
