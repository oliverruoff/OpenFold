# OpenFold

OpenFold ist ein geplanter nativer Android-Client für selbst gehostetes OpenCode 2, mit Chat auf dem Außendisplay und Sessions, Chat sowie Diffs auf dem aufgeklappten Galaxy Z Fold8.

- [Produkt-Spec](spec.md)
- [Foldable-Mockup](docs/mockups/openfold-foldable.png)
- [Android-Projekt und APK-Ausgabe](apk/README.md)

Aktuell sind Spec und Design vorhanden. Das folgende Server-Setup lässt sich unabhängig von der Android-App einrichten und testen.

## OpenCode 2 mit Docker betreiben

Verwende das offizielle Image `ghcr.io/anomalyco/opencode` mit einem festen V2-Tag. Das Beispiel nutzt den von OpenCode dokumentierten Tag `2.0.0`. Die Verzeichnisse für Konfiguration und Sessions bleiben bei einem Container-Update erhalten. [OpenCode-Docker-Dokumentation](https://opencode.ai/docs/cli/web/#docker)

Lege in einem eigenen Verzeichnis auf dem Server eine `compose.yaml` an. Das Unterverzeichnis `workspace/` enthält die Projekte, an denen OpenCode arbeiten soll. Der Container kann diese Dateien ändern.

```yaml
services:
  opencode:
    image: ghcr.io/anomalyco/opencode:2.0.0
    command: ["serve", "--hostname", "0.0.0.0", "--port", "4096"]
    restart: unless-stopped
    working_dir: /workspace
    ports:
      - "127.0.0.1:4096:4096"
    env_file: ./.env
    volumes:
      - opencode-data:/root/.local/share/opencode
      - opencode-config:/root/.config/opencode
      - ./workspace:/workspace

volumes:
  opencode-data:
  opencode-config:
```

Lege daneben die Datei `.env` mit einem eigenen starken Passwort an und halte sie außerhalb der Versionskontrolle. Ergänze bei Bedarf den API-Schlüssel deines Modellanbieters, etwa `ANTHROPIC_API_KEY`. Die Zugangsdaten für den Modellanbieter verbleiben auf dem Server. [OpenCode-Provider](https://opencode.ai/docs/providers/)

```dotenv
OPENCODE_PASSWORD=hier-ein-eigenes-langes-passwort-eintragen
```

Starte den Container im selben Verzeichnis und prüfe den V2-Endpunkt. `curl` fragt das Passwort interaktiv ab. Eine erfolgreiche Antwort enthält OpenCode-Informationen als JSON.

```sh
mkdir -p workspace
chmod 600 .env
docker compose up -d
docker compose logs --tail=50 opencode
curl --fail-with-body --user opencode http://127.0.0.1:4096/api/info
```

OpenCode lauscht im Container auf allen Interfaces. Docker veröffentlicht den Port auf dem Host nur auf Loopback. So kann der Tailscale-Proxy auf demselben Server den Container erreichen.

## Vom Handy über Tailscale zugreifen

1. Installiere Tailscale auf dem Docker-Host und auf Android und melde beide Geräte im selben Tailnet an. Falls Tailscale beim Einrichten von Serve nach HTTPS fragt, aktiviere es über den ausgegebenen Link. Die Tailnet-Regeln müssen dem Handy Zugriff auf den Server per HTTPS erlauben. [Tailscale installieren](https://tailscale.com/download)
2. Führe auf dem Docker-Host aus:

   ```sh
   sudo tailscale serve --bg http://127.0.0.1:4096
   tailscale serve status
   ```

   Serve veröffentlicht den Dienst per HTTPS für berechtigte Geräte im Tailnet und bleibt im Hintergrund aktiv. Du brauchst dafür keine öffentliche Portweiterleitung. [Tailscale Serve](https://tailscale.com/docs/reference/tailscale-cli/serve)
3. Verbinde das Handy mit Tailscale. Öffne zum Test die ausgegebene HTTPS-Adresse mit angehängtem `/api/info` im Browser und melde dich mit Benutzer `opencode` und dem Passwort aus `.env` an.
4. Trage in OpenFold die **Basisadresse** aus der Serve-Ausgabe ein, zum Beispiel `https://coding-server.mein-tailnet.ts.net`, und nutze das OpenCode-Passwort. Das Profil enthält die Basisadresse ohne `/api/info`.

Eine bereits erreichbare OpenCode-V2-URL funktioniert nach demselben Prinzip. Tailscale ist eine mögliche Art, sie bereitzustellen.
