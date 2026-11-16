# TV Home: Übergabe zwischen Codex Cloud, GitHub und ChatGPT

GitHub ist der gemeinsame **gesicherte** Quellstand. Eine neue Cloud-Aufgabe erhält stets Repository, Branch und vollständige Commit-SHA; sie verifiziert HEAD und vorhandene Änderungen zuerst. Uncommittete Dateien anderer Aufgaben werden niemals vorausgesetzt.

1. Sprint lokal prüfen und den vollständigen Quellstand committen. Produktänderungen bestimmen die notwendigen Tests; historische Ergebnisse ausdrücklich datieren.
2. Unter `docs/reviews/<Sprint>/` einen kompakten Bericht, `test-results.json` mit Befehlen, Resultaten und Herkunft sowie höchstens 6–8 echte repräsentative Renderings ablegen. Testgrafiken kennzeichnen. Keine APK, Schlüssel, Rohlogs, Archive oder Patchkopien aufnehmen.
3. Gesamte zusätzlich erreichbare Historie und Git-Objekte auf Geheimnisse, persönliche Daten und unnötige Binärdateien prüfen. Konkreten Zielbranch gegen lokale und Remote-Workflows prüfen. Keine Trigger ändern.
4. Lokalen Review-Commit erstellen, Parent, Diff, Bildhashes und Dateiumfang prüfen. **Vor jedem Push ausdrückliche Freigabe für Repository, Branch und exakte SHA einholen.** Kein automatischer PR, Merge, Tag oder Release.
5. Erst nach Freigabe exakt den bezeichneten Commit auf den bezeichneten Branch pushen, ohne Tags oder Force. Direkt davor SHA, Remote, Zielbranch und Workflows erneut prüfen; bei Abweichung stoppen. Danach Remote-SHA, unveränderten master und mögliche Actions-Läufe lesend kontrollieren.

## iPhone und PC

Im bestehenden Codex-Cloud-Zugang dieselbe Aufgabe am iPhone oder PC öffnen und dort fortsetzen. Für eine neue Aufgabe zuerst den freigegebenen Stand sichern und pushen, dann Branch und Commit ausdrücklich nennen. Nicht voraussetzen, dass die Oberfläche automatisch den letzten Branch auswählt. Je paralleler Aufgabe einen eigenen Arbeitsbranch verwenden; keine zwei Aufgaben auf denselben Zielbranch schreiben lassen. Integration erst nach Vergleich der Commits und eigener Freigabe. Gerätetests bleiben eine gesonderte Aufgabe.

Nach bestätigtem Push genügt für ChatGPT:

> TV Home <Sprint> ist auf GitHub: ordondawid2004-del/glass-tv-custom, Branch <Branch>, Commit <volle SHA>. Bitte Code, docs/reviews/<Sprint>/review.md, test-results.json und Screenshots untersuchen.

Code und kompakte Review-Dateien müssen dann nicht erneut hochgeladen werden. Der vorhandene GitHub-Zugriff muss die Dateien tatsächlich lesen können; falls ein Client Bilder nicht darstellt, deren GitHub-Dateilinks verwenden. Keine neue Verbindung oder kostenpflichtiger Dienst erforderlich. Für unabhängige APK-Hash-/Signaturprüfungen bleibt privater Zugriff auf die APK erforderlich. Berichte ersetzen keine ausgeführten Tests. APKs und vollständige Rohbelege separat privat sichern.
