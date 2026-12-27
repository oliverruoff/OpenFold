# OpenFold

OpenFold ist ein Android-Client für OpenCode 2. OpenCode läuft auf deinem Rechner. Auf dem Handy kannst du dieselben Sessions live mitlesen und weiterführen, auch unterwegs über dein privates Tailnet.

**[OpenFold 0.2.3 für Android herunterladen (Debug-APK)](apk/dist/OpenFold-0.2.3-debug.apk?raw=true)** · [Build-Anleitung](apk/README.md) · [API-Abdeckung](docs/api-coverage.md) · [Produkt-Spec](spec.md) · [Foldable-Mockup](docs/mockups/openfold-foldable.png)

## 1. OpenCode lokal starten

Die folgenden Befehle gelten für macOS und Linux mit OpenCode 2.6.7. Falls OpenCode fehlt, installiere es über die [offizielle Anleitung](https://opencode.ai/docs/) oder mit npm:

```sh
npm install -g @opencode/cli
opencode --version
```

Öffne dein Projekt im Terminal und starte die TUI:

```sh
cd ~/Documents/develop/OpenFold  # durch deinen Projektordner ersetzen
opencode
```

`opencode` startet den gemeinsamen Hintergrunddienst automatisch. Du kannst die TUI schließen und später vom Handy aus weiterarbeiten. Der Rechner muss dabei wach und erreichbar bleiben. Für andere Projekte öffnest du `opencode` im jeweiligen Ordner unter demselben Benutzerkonto.

### Dienst und Sessions verwalten

```sh
opencode service start     # nur den Dienst starten, ohne TUI
opencode service status    # lokale Adresse und Port anzeigen
opencode api get /api/info # Verbindung zum Dienst prüfen
opencode session list      # Hauptsessions des aktuellen Projekts
opencode --continue        # letzte Session fortsetzen
opencode --session ses_…   # durch eine ID aus der Liste ersetzen
```

Bei Bedarf kannst du den Dienst neu starten oder beenden. Das unterbricht verbundene Clients:

```sh
opencode service restart
opencode service stop
```

**Wann brauche ich `opencode serve`?** Für den normalen Betrieb reicht der Hintergrunddienst. Für einen separaten Vordergrundserver kannst du `opencode serve --hostname 127.0.0.1 --port 4096` ausführen und mit `Ctrl+C` beenden. `opencode pair` koppelt den Hintergrunddienst. Verwende für die folgenden Schritte daher die Adresse aus `opencode service status`.

## 2. Handy verbinden

OpenFold 0.2.0 unterstützt die offizielle [OpenCode-Kopplung](https://opencode.ai/docs/cli/web/). Du musst kein eigenes Passwort festlegen oder eintippen. OpenCode prüft den Einmallink und OpenFold speichert den erhaltenen Sitzungsschlüssel verschlüsselt auf dem Gerät. Die Kopplung gilt pro Gerät und Server.

### Über das private Tailnet (WLAN oder unterwegs)

1. [Tailscale installieren](https://tailscale.com/download) und Rechner und Handy im selben Tailnet anmelden. Beschränke den Zugriff in den Tailnet-Regeln auf deine Geräte. OpenCode kann Dateien ändern und Shell-Befehle ausführen.
2. Auf dem Rechner die lokale Adresse prüfen und über [Tailscale Serve](https://tailscale.com/docs/reference/tailscale-cli/serve) freigeben. Falls der Dienst einen anderen Port meldet, ersetze `49374` entsprechend. Bei der ersten Einrichtung ggf. HTTPS über den angezeigten Link aktivieren.

   ```sh
   opencode service status
   tailscale serve --bg http://127.0.0.1:49374
   tailscale serve status
   ```

3. Ersetze die Beispieladresse durch die ausgegebene HTTPS-Adresse und erzeuge einen Einmallink:

   ```sh
   opencode pair --url https://mac.example.ts.net
   ```

4. Öffne **Server hinzufügen → QR-Code scannen und verbinden**, erlaube die Kamera und scanne den Code im Terminal. OpenFold prüft die HTTPS-Verbindung und speichert das Profil automatisch. Alternativ den vollständigen Link inklusive `/auth/connect/…` als Serveradresse einfügen und **Speichern** antippen. Der Link gilt fünf Minuten und nur einmal. Öffne ihn vorher nicht im Browser.

   Bei HTTP 502 kann sich der lokale Port geändert haben. In PowerShell aktualisierst du die bestehende Weiterleitung mit `tailscale serve --bg (opencode service status)` und erzeugst anschließend einen neuen Code.

Für spätere Verbindungen reicht das gespeicherte Profil. Serve läuft im Hintergrund. Der Dienst bleibt an Loopback gebunden. Du brauchst weder eine Router-Freigabe noch Tailscale Funnel. Um die Freigabe auf dem Standard-HTTPS-Port wieder zu entfernen:

```sh
tailscale serve --https=443 off
```

### Lokal über USB ohne Tailnet

Mit [Android Platform Tools](https://developer.android.com/tools/releases/platform-tools) und aktiviertem USB-Debugging kannst du den Dienst zum Testen direkt ans Handy weiterleiten. Bestätige die Debugging-Anfrage auf dem Gerät.

```sh
adb devices
adb reverse tcp:49374 tcp:49374
opencode pair --url http://127.0.0.1:49374
```

Füge den Einmallink wie oben in OpenFold ein. Bei abweichendem Dienstport ändere den zweiten Port von `adb reverse`. Nach dem Abziehen des Kabels musst du die Weiterleitung beim nächsten Anschließen erneut einrichten. Zum Entfernen: `adb reverse --remove tcp:49374`.

## 3. Zwischen Shell und Handy wechseln

**Aufteilung anpassen:** Ziehe im aufgeklappten Modus die Griffe zwischen Sessions, Chat und Diffs nach links oder rechts. OpenFold merkt sich die Aufteilung je Ansicht. Nach einer Änderung erscheint unter dem ersten Griff ein kleiner Kreispfeil. Ein Tipp setzt alle Breiten der aktuellen Ansicht zurück. Eine durch ein Scharnier vorgegebene Trennung bleibt fest.

OpenFold lädt alle Seiten der Sessionliste und gruppiert sie nach dem vollständigen Arbeitsordner. Die Suche findet Ordner und Titel. `●` markiert laufende Sessions, `↳` eine Untersession. Archivierte Sessions sind beschriftet.

- **Chat** zeigt den nativen Verlauf mit Live-Updates und speichert Entwürfe pro Session. Für Slash-Vorschläge funktionieren auch Pfeiltasten und Tab. Enter sendet, Umschalt+Enter fügt einen Zeilenumbruch ein.
- **TUI** startet die originale OpenCode-CLI auf dem Server mit der gewählten Session. Hier stehen die dort installierten Befehle, `@`-Vervollständigung und Tastenkürzel zur Verfügung. Die Tastenleiste lässt sich seitlich scrollen. Beim Verlassen schließt OpenFold diesen TUI-Prozess. Sende Entwürfe vorher ab. Wechsle Sessions über die OpenFold-Liste, damit auch Chat und Diff der Auswahl folgen.
- **Terminal** öffnet eine separate Shell im Arbeitsordner.

## Fehlersuche

- **Keine Verbindung:** `opencode service status`, `opencode api get /api/info`, `tailscale status` und `tailscale serve status` prüfen. Im Tailnet muss die HTTPS-Adresse auf den aktuellen lokalen Dienstport zeigen.
- **Session fehlt:** Prüfe Benutzerkonto, Server und Ordnerfilter. Eine andere Maschine oder ein eigener Container kann einen separaten Datenbestand haben.
- **TUI oder Live-Chat hängt:** Der Host benötigt `opencode` im `PATH` und PTY-Unterstützung. Ein eigener Reverse Proxy muss `/api/event` ohne Pufferung weiterleiten und WebSocket-Upgrades für `/api/pty/…/connect` erlauben.
