# OpenFold

## Ziel

OpenFold ist ein nativer Android-Client für selbst gehostetes OpenCode 2. Die App verbindet sich direkt mit einer eingegebenen Serveradresse. Der primäre Arbeitsplatz ist das aufgeklappte Galaxy Z Fold8 im Querformat mit Sessions, Chat und Diffs nebeneinander. Auf dem Außendisplay und schmalen Smartphones steht der Chat im Mittelpunkt.

## Lieferumfang

Die erste nutzbare Version umfasst Serverprofile, Projekte und Sessions, den vollständigen interaktiven Chat-Workflow und die Ansicht der Session-Diffs. Dateien bearbeiten, stagen und committen kann der Nutzer bereits über den Agenten im Chat, sofern der Server und seine Berechtigungen das zulassen. Separate Editoren, Git-Bedienelemente und ein natives Terminal folgen gegebenenfalls später.

OpenCode **V2** ist der API-Standard. V1-Unterstützung ist nicht vorgesehen. Vor Beginn der Integration eine konkrete veröffentlichte V2-Version als Testbasis festlegen und dokumentieren. Die App zeigt erkannte inkompatible Versionen verständlich an.

Langfristiges Ziel ist die Abdeckung der gesamten veröffentlichten V2-Server-API. Beim Implementieren eine Abdeckungsmatrix führen, mit Methode, Route, OpenCode-Version, zugehöriger App-Funktion und Verifikationsstatus. Protokoll-, Diagnose- und Verwaltungsrouten werden mit ihrer tatsächlichen Rolle erfasst. Eine Route gilt erst als umgesetzt, wenn ihr Verhalten aus dem vorgesehenen Einstiegspunkt überprüft wurde. Die erste Version braucht die Routen für ihren Lieferumfang. Dateisuche, Anhänge, Befehlsauswahl, weitere Session-Aktionen, Terminal, Git- und Workspace-Werkzeuge, Provider, MCP und Konfiguration sind mögliche Folgepakete gemäß API-Matrix.

## Layout

| Fenster | Hauptansicht |
| --- | --- |
| Aufgeklapptes Galaxy Z Fold8, Vollbild im Querformat | Links Projekte und Sessions, mittig Chat und Eingabe, rechts geänderte Dateien und Diff-Vorschau. Der Chat hat den größten Anteil. |
| Breite Fenster anderer Geräte | Dieselbe Dreispaltenansicht, sobald alle Bereiche sinnvoll bedienbar sind. |
| Mittlere Breite | Chat mit einer Seitenleiste. Die jeweils andere bleibt per Tap erreichbar. |
| Außendisplay und schmale Smartphone-Fenster | Chat im Vollbild. Oben links Projekt- und Session-Auswahl mit Serverwechsel, oben rechts Änderungen und Diffs. |

- Querformat auf dem aufgeklappten Fold8 ist das primäre Design- und Abnahmeformat. Kein Ausrichtungs-Lock. Beim Aufklappen ohne Drehung erscheint ebenfalls die Dreispaltenansicht, sofern die nutzbare Fensterbreite reicht. Sonst greift das passende schmalere Layout.
- Layout nach tatsächlich verfügbarer Fensterbreite in dp und nutzbaren Bereichen wählen. Systemleisten, Schriftgröße, Split-Screen und ein trennendes Scharnier berücksichtigen. Keine Modellnamen-Abfrage als Layoutregel. Schwellen anhand von Mindestbreiten für die drei Spalten festlegen und auf dem Fold8 prüfen.
- Session, Prompt-Entwurf, Chat-Scrollposition und gewählter Diff bleiben beim Falten, Drehen und Ändern der Fenstergröße erhalten. Die Tastatur verdeckt die Eingabe und den Senden-Button nicht.
- Ein Tap auf einen Diff öffnet eine größere Leseansicht. Zurück führt zur bisherigen Session und Dateiauswahl.
- Auf dem Außendisplay schweben die Einstiege für Sessions und Änderungen oberhalb des Chats. Aufgeklappt sitzen ein Hamburger-Menü und ein Plus im Kopf der linken Session-Spalte. Das Menü öffnet Serverprofile, Darstellung und Einstellungen. Das Session-Plus legt im gewählten Projekt eine Session an und öffnet sie im Chat. Dieselbe Aktion steht im kompakten Session-Menü bereit.
- Das schwebende Texteingabefeld und der Senden-Button bilden eine gemeinsame Glaspille. Sobald Anhänge unterstützt werden, öffnet ein links in die Pille integriertes Plus die Dateiauswahl. Bis dahin bleibt dieser Platz frei.

## Stil und Sprache

- Neutrale Grundpalette mit leicht cremefarbenem Hellmodus und tiefem Graphit im Dunkelmodus. Beide Hintergründe erhalten eine statische, sehr feine Körnung. Nutzerauswahl für die Helligkeit: System, Hell oder Dunkel. Everforest-Grün ist separat als optionaler Akzent für Auswahl und aktive Bedienelemente wählbar.
- Menüs und Eingabe erhalten eine zurückhaltende neutrale Glasoptik. Die Oberfläche bleibt auch bei schwebenden Elementen und vergrößerter Schrift gut lesbar.
- Deutsch und Englisch mit automatischer Auswahl über die Systemsprache und Englisch als Rückfall. Alle sichtbaren Texte über Android-String-Ressourcen.
- Subtile Matrix-Anmutung durch **IBM Plex Mono** für Überschriften, Bedienelemente, Session-Titel, Pfade, Codeblöcke und Diffs. Längere Chat-Nachrichten und Fließtext in **IBM Plex Sans** setzen. Beide Schriften lokal mit der App ausliefern und in beiden Themes verwenden.
- Diffs verwenden Rot für entfernte und Grün für hinzugefügte Zeilen, jeweils mit `−` und `+`. Der Chat unterstützt semantische Farben aus OpenCode-Ausgaben und Syntaxhervorhebung. Lesbarkeit auf dem Außendisplay und bei vergrößerter Systemschrift sowie Bedienung mit TalkBack prüfen.

Das [Design-Mockup](docs/mockups/openfold-foldable.png) zeigt das Außendisplay im hellen und das aufgeklappte Layout im dunklen Modus. Das Plus im Eingabefeld zeigt die geplante Position für Anhänge.

## Verbindungen und Einführung

1. Beim ersten Start kurz erklären: „OpenFold verbindet sich mit OpenCode auf deinem Rechner oder Server. Starte dort OpenCode 2 und gib hier seine erreichbare Adresse ein.“
2. In einer aufklappbaren Hilfe ein Beispiel zeigen, etwa `opencode serve --hostname 0.0.0.0 --port 4096`, mit dem Hinweis auf erreichbare Adresse, Port und Serverpasswort. `0.0.0.0` ist die Bind-Adresse. In die App gehört die IP oder URL, über die das Handy den Host erreicht.
3. Serverprofil mit optionalem Anzeigenamen, Adresse und OpenCode-Passwort anlegen. Hostnamen und IP-Adressen, explizite Ports sowie vollständige HTTP(S)-URLs unterstützen. Bei einer nackten Adresse das ergänzte Schema vor dem Test sichtbar machen. Einen eingegebenen Pfadpräfix beim Aufbau der API- und Stream-URLs erhalten.
4. Über „Verbindung testen“ den dokumentierten V2-Informationsendpunkt `GET /api/info` aufrufen und die OpenCode-Antwort validieren. Die Anmeldung für den ersten Lieferumfang verwendet die dokumentierte Basic-Authentifizierung von OpenCode 2 mit Benutzer `opencode`.
5. Mehrere Profile hinzufügen, bearbeiten, entfernen und aktivieren. Ein Profil speichert genau eine Adresse. Zwei Adressen zur gleichen OpenCode-Instanz können als zwei Profile hinzugefügt werden. Hosting, DNS, VPN und Routing liegen außerhalb der App. Die App benötigt lediglich eine erreichbare Adresse.
6. Aktives Profil sowie zuletzt gewähltes Projekt und zuletzt gewählte Session je Profil erhalten. Beim Wechsel die UI und den Stream eindeutig dem Zielprofil zuordnen. Späte Antworten des vorherigen Profils dürfen die aktuelle Ansicht nicht überschreiben.

HTTPS für öffentliche URLs vorsehen. HTTP für explizit gewählte private Verbindungen unterstützen und vor dem Senden des Passworts als unverschlüsselt kennzeichnen. Zugangsdaten verschlüsselt mit Android Keystore absichern, aus Logs und Backups ausschließen und ausschließlich an den konfigurierten Server senden. Reguläre TLS-Validierung verwenden.

Eigene Fehlerzustände für ungültige Adresse, fehlende oder falsche Zugangsdaten, nicht erreichbaren Server, Zertifikatsfehler, inkompatible API-Version und erreichbaren Dienst ohne gültige OpenCode-Antwort. Bei Nichterreichbarkeit anbieten, die Adresse und den laufenden OpenCode-Server zu prüfen. Nach Korrektur lässt sich der Test wiederholen.

## Sessions, Chat und Diffs

- **Sessions.** Projekte beziehungsweise Arbeitsverzeichnisse aus der V2-API anzeigen und auswählen. Sessions im passenden Kontext auflisten, öffnen und anlegen. Bestehende Historie und aktuelle Aktivität laden. Lade-, Leer- und Fehlerzustände darstellen.
- **Chat.** Modell und Agent aus den serverseitig angebotenen Optionen wählen. Prompts senden, Antworten inkrementell anzeigen und laufende Arbeit abbrechen können. Markdown, Codeblöcke, Tool-Aufrufe und deren Ergebnisse darstellen. Auf Berechtigungsanfragen und Rückfragen antworten.
- **Diffs.** Die zur gewählten Session gehörenden Änderungen aus der OpenCode-API anzeigen. Dateien mit Status und verfügbaren Änderungszahlen auflisten. Pro Datei einen Unified Diff mit Dateiname, Zeilennummern, Kontext und klar markierten Änderungen darstellen. Bei Bedarf horizontal scrollen. Leere Diffs und Dateien ohne Textdiff verständlich anzeigen. Die Ansicht nach relevanten Serverereignissen und nach Wiederverbindung aktualisieren.
- **Wiederverbindung.** Bei Stream-Abbruch den Zustand anzeigen und automatisch mit begrenztem Backoff erneut verbinden. Nach Wiederverbindung Sessionstatus, Historie, offene Anfragen und Diffs mit dem Serverstand abgleichen. Bereits angezeigte Nachrichten nicht verdoppeln. Einen Prompt mit unklarem Sendestatus nicht automatisch erneut abschicken. UI-Zustand und serverseitige Arbeit beim Falten oder Drehen erhalten.

## Technische Umsetzung

- Das Android-Projekt liegt vollständig in `apk/`, einschließlich Gradle-Wrapper, App-Quellcode, Ressourcen und Tests. Installierbare Builds werden in `apk/dist/` abgelegt. Die Serveranleitung steht in der [README](README.md).

- Kotlin, Jetpack Compose, Material 3 Adaptive und Jetpack WindowManager. Eine native Activity mit gemeinsamem UI-Zustand für alle Fensterlayouts.
- Typisierter V2-Client für HTTP-Aufrufe und den dokumentierten Event-Stream. Kontext aus aktivem Profil, Projekt und Session explizit an Datenzugriffe binden. OpenCode bleibt die Quelle für Sessiondaten und Agentenstatus.
- ViewModels und ein vom Layout entkoppelter Stream-Lebenszyklus halten laufende Sessions bei Konfigurationswechseln stabil. Wiederherstellbaren UI-Zustand separat vom Serverzustand speichern.
- Reihenfolge der Implementierung: App-Gerüst und Verbindungstest, Projekt- und Session-Auswahl, Chat mit Live-Events, Session-Diffs, adaptive Hauptansicht und Geräteabnahme.

## Abnahme der ersten Version

- **Fold8.** Außen einen Prompt senden, während des Streamings aufklappen und im voll aufgeklappten Querformat Sessions, Chat und Diffs gleichzeitig sehen. Einen Diff öffnen, zuklappen und in derselben Session weiterarbeiten. Entwurf, Verlauf, Scrollposition und ausgewählter Diff bleiben erhalten.
- **Responsive.** Außendisplay, aufgeklapptes Hoch- und Querformat, gewöhnliches Smartphone und Split-Screen prüfen. Eingabe und Navigation bleiben mit geöffneter Tastatur und größerer Schrift erreichbar.
- **Verbindungen.** Eine IP und eine HTTPS-URL als Profile speichern. Zwischen zwei Profilen mit unterschiedlichem Sessionbestand wechseln. Unpassende Zugangsdaten, unerreichbaren Host, TLS-Fehler und einen erreichbaren fremden Webdienst prüfen.
- **Coding-Workflow.** Gegen die dokumentierte V2-Testversion eine bestehende Session öffnen, eine neue anlegen, einen Prompt streamen, eine Berechtigungsanfrage und eine Rückfrage beantworten, eine Session mit Änderungen prüfen und eine laufende Antwort abbrechen.
- **Netzunterbrechung.** Netzwerk während eines Streams unterbrechen und wiederherstellen. Der Chat gleicht sich mit dem Server ab. Es entstehen keine doppelten Prompts oder Nachrichten.
- **Darstellung.** Deutsch und Englisch sowie System-, Hell- und Dunkelmodus prüfen.

## Referenzen

- [OpenCode V2 Server-API](https://opencode.ai/docs/build/api)
- [OpenCode Serverbetrieb und Authentifizierung](https://opencode.ai/docs/cli/web/)
- [Android-Leitfaden für adaptive Apps](https://developer.android.com/develop/adaptive-apps/guides/get-started-with-adaptive-apps)
- [Samsung Galaxy Z Fold8](https://www.samsung.com/us/smartphones/galaxy-z-fold8/)
