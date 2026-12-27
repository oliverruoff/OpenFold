# OpenFold für Android

[Android-APK herunterladen](dist/OpenFold-0.2.6-debug.apk)

0.2.6 startet die TUI auf Windows über `cmd.exe` und nutzt den gemeinsamen OpenCode-Hintergrunddienst des Benutzerkontos. So funktioniert auch die npm-Installation mit `opencode.cmd`.

0.2.5 erkennt die JSON-QR-Codes von `opencode pair` und aktualisiert 0.2.0–0.2.2 sowie 0.2.4 direkt. Die reguläre 0.2.3 hat eine abweichende Signatur. OpenFold QR ist eine separate App.

Für kompatible Debug-Updates `openfold.debugKeystore` in `apk/local.properties` auf den absoluten Pfad zum ursprünglichen OpenFold.keystore setzen (unter Windows mit `/`). Vor Veröffentlichung den SHA-256-Fingerabdruck mit `apksigner verify --print-certs` prüfen: `38c74342881b4beb7e1dcbde1104d2b63bd158206b3ca87028b9f487ff12eed5`.

Öffne `apk/` als Projekt in Android Studio oder baue es mit **JDK 17** und dem **Android SDK 35**. Der Gradle-Wrapper verwendet Gradle 8.11.1. Die App unterstützt Android 8.0 (API 26) und neuer.

```sh
cd apk
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
mkdir -p dist
cp app/build/outputs/apk/debug/app-debug.apk dist/OpenFold-0.2.6-debug.apk
```

Die APK ist ein mit dem Android-Debugschlüssel signierter Build. Die aktuelle APK liegt unter `dist/`.

Die [Serveranleitung](../README.md) beschreibt den lokalen Hintergrunddienst und die Einmalkopplung über USB oder das private Tailnet mit OpenCode 2.6.7.

Die [Abdeckungsmatrix](../docs/api-coverage.md) basiert auf dem OpenAPI-Dokument aus `GET /openapi.json` des veröffentlichten Servers 2.4.5. Die App bündelt [IBM Plex Mono und IBM Plex Sans unter SIL OFL](app/src/main/res/raw/ibm_plex_license.txt).

## Verifikation

- 22 JVM-Tests bestanden. Im Android-35-Emulator wurden beide Griffe, Zurücksetzen, Neustart und der Wechsel zwischen zwei und drei Spalten geprüft.
- Mit einem passwortgeschützten OpenCode 2.6.7 wurden die Ordnergruppen, der Wechsel zwischen Sessions, die Wiederherstellung der Auswahl, eine extern angelegte Session, eine live empfangene Shell-Ausgabe und `/mod` mit Tab im nativen Chat geprüft. Im TUI-Tab wurden Sessiontitel und originale Slash-Vorschläge bei geöffneter Bildschirmtastatur geprüft. Der Test lief direkt gegen den Server, ohne Reverse Proxy. Ein laufender Modellstream beim Einstieg wurde mit simulierten Events im JVM-Test geprüft.
- Mit einem echten OpenCode-2.4.5-Server wurden im Emulator zwei Serverprofile, bestehende und neue Sessions, Modell- und Agentenwahl, Live-Chat, Abbruch, Berechtigungsantwort, das Beantworten und Verwerfen von Rückfragen sowie die Diff-Leseansicht geprüft.
- Bei einer unterbrochenen Verbindung während der Generierung erschien die Wiederverbindungsanzeige. Der Verlauf wurde nach Wiederverbindung synchronisiert. Die Serverhistorie enthielt den gesendeten Prompt einmal.
- Im Foldable-Emulator wechselte die App zwischen schmaler und aufgeklappter Queransicht. Die Diff-Leseansicht und der Entwurf blieben beim Zuklappen erhalten. Im Smartphone-Emulator war die Eingabe mit Tastatur und Schriftgröße 1,5× erreichbar. Deutsch und Englisch sowie die drei Helligkeitsoptionen wurden im Emulator geprüft.
- Passwortfehler, ein nicht vertrauenswürdiges TLS-Zertifikat und ein erreichbarer fremder Webdienst wurden im Emulator erkannt. Die Abnahme auf einem physischen Fold8, reguläres Android-Split-Screen, ein vollständiger TalkBack-Durchlauf und ein erfolgreiches HTTPS-Profil mit vertrauenswürdigem Zertifikat sind noch offen.
