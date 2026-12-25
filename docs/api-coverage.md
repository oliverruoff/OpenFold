# OpenCode-V2-API-Abdeckung

Die Testbasis ist OpenCode **2.4.5**. Die Matrix erfasst alle 205 Operationen aus `GET /openapi.json` des laufenden Releases. Die Routen außerhalb des ersten Lieferumfangs sind mit ihrer Funktion laut Serverdokumentation erfasst. [OpenCode Server-API](https://opencode.ai/docs/build/api/) · [OpenCode CLI 2.4.5](https://www.npmjs.com/package/@opencode/cli/v/2.4.5)

„Geprüft im Emulator“ bedeutet, dass der Android-Einstiegspunkt mit einem laufenden OpenCode-2.4.5-Server ausgeführt wurde. Detailangaben beschreiben den geprüften Teil einer Route.

| Methode | Route | OpenCode | App-Funktion oder Protokollrolle | Verifikation |
| --- | --- | --- | --- | --- |
| `GET` | `/api/agent` | 2.4.5 | Agentenauswahl | Geprüft im Emulator mit 2.4.5 |
| `GET` | `/api/agent/{agentID}` | 2.4.5 | Mögliche Folgefunktion · Get agent | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/command` | 2.4.5 | Mögliche Folgefunktion · List commands | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/config` | 2.4.5 | Verwaltung · Get configuration | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/config/shell` | 2.4.5 | Verwaltung · List available shells | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/credential` | 2.4.5 | Verwaltung · List credentials | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/credential` | 2.4.5 | Verwaltung · Create credential | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/credential/{credentialID}` | 2.4.5 | Verwaltung · Remove credential | Außerhalb des ersten Lieferumfangs |
| `PATCH` | `/api/credential/{credentialID}` | 2.4.5 | Verwaltung · Update credential | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/credential/{credentialID}/activate` | 2.4.5 | Verwaltung · Activate credential | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/debug/heap-dump` | 2.4.5 | Diagnose · Write a heap snapshot | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/debug/location` | 2.4.5 | Diagnose · Evict a loaded location | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/debug/location` | 2.4.5 | Diagnose · List loaded locations | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/event` | 2.4.5 | SSE-Protokoll für Text-Deltas, Status und Aktualisierung | Geprüft im Emulator mit 2.4.5 |
| `GET` | `/api/experimental/artifacts` | 2.4.5 | Mögliche Folgefunktion · List artifacts | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/artifacts` | 2.4.5 | Mögliche Folgefunktion · Create artifact | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/artifacts/providers` | 2.4.5 | Mögliche Folgefunktion · List artifact providers | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/experimental/artifacts/{artifactID}` | 2.4.5 | Mögliche Folgefunktion · Delete artifact | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/artifacts/{artifactID}` | 2.4.5 | Mögliche Folgefunktion · Read artifact | Außerhalb des ersten Lieferumfangs |
| `PATCH` | `/api/experimental/artifacts/{artifactID}` | 2.4.5 | Mögliche Folgefunktion · Update artifact | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/artifacts/{artifactID}/view/*` | 2.4.5 | Mögliche Folgefunktion · View local artifact | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/automation` | 2.4.5 | Mögliche Folgefunktion · List automations | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/automation` | 2.4.5 | Mögliche Folgefunktion · Create automation | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/experimental/automation/{automationID}` | 2.4.5 | Mögliche Folgefunktion · Delete automation | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/automation/{automationID}` | 2.4.5 | Mögliche Folgefunktion · Get automation | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/automation/{automationID}/pause` | 2.4.5 | Mögliche Folgefunktion · Pause automation | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/automation/{automationID}/resume` | 2.4.5 | Mögliche Folgefunktion · Resume automation | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/automation/{automationID}/run` | 2.4.5 | Mögliche Folgefunktion · Run automation now | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/blob` | 2.4.5 | Mögliche Folgefunktion · List blobs | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/blob` | 2.4.5 | Mögliche Folgefunktion · Create blob | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/experimental/blob/{blobID}` | 2.4.5 | Mögliche Folgefunktion · Delete blob | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/blob/{blobID}` | 2.4.5 | Mögliche Folgefunktion · Get blob | Außerhalb des ersten Lieferumfangs |
| `PATCH` | `/api/experimental/blob/{blobID}` | 2.4.5 | Mögliche Folgefunktion · Update blob | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/blob/{blobID}/content` | 2.4.5 | Mögliche Folgefunktion · Read blob content | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/browser/tunnel` | 2.4.5 | Transportprotokoll · Open a browser attachment binary stream tunnel | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/client-mcp` | 2.4.5 | Verwaltung · Attach client MCP server | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/client-mcp/token` | 2.4.5 | Verwaltung · Create client MCP WebSocket token | Außerhalb des ersten Lieferumfangs |
| `PATCH` | `/api/experimental/config` | 2.4.5 | Verwaltung · Update global configuration | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/flag` | 2.4.5 | Mögliche Folgefunktion · Get feature flags | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/experimental/fs/watch` | 2.4.5 | Mögliche Folgefunktion · Unwatch file | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/fs/watch` | 2.4.5 | Mögliche Folgefunktion · Watch file | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/fs/write` | 2.4.5 | Mögliche Folgefunktion · Write file | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/generate` | 2.4.5 | Mögliche Folgefunktion · Generate text (deprecated path) | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/generate/decisions` | 2.4.5 | Mögliche Folgefunktion · Generate decisions | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/generate/image` | 2.4.5 | Mögliche Folgefunktion · Generate images | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/generate/text` | 2.4.5 | Mögliche Folgefunktion · Generate text | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/generate/video` | 2.4.5 | Mögliche Folgefunktion · Create a video generation | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/generate/video/{id}` | 2.4.5 | Mögliche Folgefunktion · Read a video generation | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/integration/wellknown` | 2.4.5 | Verwaltung · Add wellknown integration | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/job` | 2.4.5 | Mögliche Folgefunktion · List background jobs | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/job/{id}/cancel` | 2.4.5 | Mögliche Folgefunktion · Cancel background job | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/machine` | 2.4.5 | Mögliche Folgefunktion · List machines | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/machine` | 2.4.5 | Mögliche Folgefunktion · Add or invite a machine | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/machine/file/list` | 2.4.5 | Mögliche Folgefunktion · List a machine directory | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/machine/file/read` | 2.4.5 | Mögliche Folgefunktion · Read a machine file | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/machine/file/ticket` | 2.4.5 | Mögliche Folgefunktion · Create a machine file URL | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/machine/link` | 2.4.5 | Mögliche Folgefunktion · Connect a machine | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/experimental/machine/{name}` | 2.4.5 | Mögliche Folgefunktion · Remove a machine | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/machine/{name}/update` | 2.4.5 | Mögliche Folgefunktion · Update a machine's worker | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/experimental/mcp/{server}` | 2.4.5 | Verwaltung · Remove MCP server | Außerhalb des ersten Lieferumfangs |
| `PUT` | `/api/experimental/mcp/{server}` | 2.4.5 | Verwaltung · Add MCP server | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/mcp/{server}/connect` | 2.4.5 | Verwaltung · Connect MCP server | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/mcp/{server}/disconnect` | 2.4.5 | Verwaltung · Disconnect MCP server | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/media/{hash}` | 2.4.5 | Mögliche Folgefunktion · Read media blob | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/migration/v1` | 2.4.5 | Migration · Get V1 migration status | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/persistent-pty/handoff` | 2.4.5 | Protokoll / Verwaltung · experimental.persistentPty.handoff | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/persistent-pty/shutdown` | 2.4.5 | Protokoll / Verwaltung · experimental.persistentPty.shutdown | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/experimental/persistent-pty/{ptyID}` | 2.4.5 | Protokoll / Verwaltung · experimental.persistentPty.remove | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/persistent-pty/{ptyID}` | 2.4.5 | Protokoll / Verwaltung · experimental.persistentPty.get | Außerhalb des ersten Lieferumfangs |
| `PUT` | `/api/experimental/persistent-pty/{ptyID}` | 2.4.5 | Protokoll / Verwaltung · experimental.persistentPty.update | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/persistent-pty/{ptyID}/connect` | 2.4.5 | Transportprotokoll · Connect to a persistent PTY | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/persistent-pty/{ptyID}/connect-token` | 2.4.5 | Transportprotokoll · experimental.persistentPty.connectToken | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/persistent-pty/{ptyID}/snapshot` | 2.4.5 | Protokoll / Verwaltung · experimental.persistentPty.snapshot | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/push` | 2.4.5 | Mögliche Folgefunktion · Get push settings | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/experimental/push/device/{deviceID}` | 2.4.5 | Mögliche Folgefunktion · Remove a phone | Außerhalb des ersten Lieferumfangs |
| `PATCH` | `/api/experimental/push/device/{deviceID}` | 2.4.5 | Mögliche Folgefunktion · Update a phone | Außerhalb des ersten Lieferumfangs |
| `PUT` | `/api/experimental/push/device/{deviceID}` | 2.4.5 | Mögliche Folgefunktion · Register a phone | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/experimental/push/device/{deviceID}/session/{sessionID}` | 2.4.5 | Mögliche Folgefunktion · Clear a phone's session bell | Außerhalb des ersten Lieferumfangs |
| `PUT` | `/api/experimental/push/device/{deviceID}/session/{sessionID}` | 2.4.5 | Mögliche Folgefunktion · Set a phone's session bell | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/experimental/push/session/{sessionID}` | 2.4.5 | Mögliche Folgefunktion · Clear a session bell | Außerhalb des ersten Lieferumfangs |
| `PUT` | `/api/experimental/push/session/{sessionID}` | 2.4.5 | Mögliche Folgefunktion · Set a session bell | Außerhalb des ersten Lieferumfangs |
| `PUT` | `/api/experimental/push/settings` | 2.4.5 | Mögliche Folgefunktion · Pause all notifications | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/session/import` | 2.4.5 | Mögliche Folgefunktion · Import session | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/session/stats` | 2.4.5 | Mögliche Folgefunktion · Get session statistics | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/session/{sessionID}/export` | 2.4.5 | Mögliche Folgefunktion · Export session | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/session/{sessionID}/instructions/entries` | 2.4.5 | Mögliche Folgefunktion · List instruction entries | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/experimental/session/{sessionID}/instructions/entries/{key}` | 2.4.5 | Mögliche Folgefunktion · Remove instruction entry | Außerhalb des ersten Lieferumfangs |
| `PUT` | `/api/experimental/session/{sessionID}/instructions/entries/{key}` | 2.4.5 | Mögliche Folgefunktion · Put instruction entry | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/session/{sessionID}/log` | 2.4.5 | Mögliche Folgefunktion · Read the session log | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/session/{sessionID}/skill` | 2.4.5 | Mögliche Folgefunktion · Activate skill | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/session/{sessionID}/terminal` | 2.4.5 | Protokoll / Verwaltung · experimental.persistentPty.list | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/session/{sessionID}/terminal` | 2.4.5 | Protokoll / Verwaltung · experimental.persistentPty.create | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/session/{sessionID}/terminal/read` | 2.4.5 | Protokoll / Verwaltung · Read the session's most recently controlled terminal | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/session/{sessionID}/wait` | 2.4.5 | Mögliche Folgefunktion · Wait for session | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/skill/{skillID}/file/*` | 2.4.5 | Mögliche Folgefunktion · Read skill file | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/space/reset` | 2.4.5 | Mögliche Folgefunktion · Reset revisions | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/space/subscribe` | 2.4.5 | Mögliche Folgefunktion · Subscribe stream | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/space/sync` | 2.4.5 | Mögliche Folgefunktion · Sync spaces | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/space/unsubscribe` | 2.4.5 | Mögliche Folgefunktion · Unsubscribe stream | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/space/write` | 2.4.5 | Mögliche Folgefunktion · Write values | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/usage/limits` | 2.4.5 | Mögliche Folgefunktion · Get usage limits | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/experimental/voice/models` | 2.4.5 | Mögliche Folgefunktion · List voice models | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/experimental/voice/session` | 2.4.5 | Mögliche Folgefunktion · Create voice session | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/form` | 2.4.5 | Mögliche Folgefunktion · List pending forms | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/fs/find` | 2.4.5 | Mögliche Folgefunktion · Find files | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/fs/list` | 2.4.5 | Mögliche Folgefunktion · List directory | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/fs/read/*` | 2.4.5 | Mögliche Folgefunktion · Read file | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/info` | 2.4.5 | Verbindungstest beim Anlegen und Öffnen eines Profils | Geprüft im Emulator mit 2.4.5 |
| `GET` | `/api/integration` | 2.4.5 | Verwaltung · List integrations | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/integration/{integrationID}` | 2.4.5 | Verwaltung · Get integration | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/integration/{integrationID}/connect/command` | 2.4.5 | Verwaltung · Begin command connection | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/integration/{integrationID}/connect/command/{attemptID}` | 2.4.5 | Verwaltung · Cancel command connection | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/integration/{integrationID}/connect/command/{attemptID}` | 2.4.5 | Verwaltung · Get command attempt status | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/integration/{integrationID}/connect/external` | 2.4.5 | Verwaltung · Connect with external credentials | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/integration/{integrationID}/connect/key` | 2.4.5 | Verwaltung · Connect with key | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/integration/{integrationID}/connect/oauth` | 2.4.5 | Verwaltung · Begin OAuth connection | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/integration/{integrationID}/connect/oauth/{attemptID}` | 2.4.5 | Verwaltung · Cancel OAuth connection | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/integration/{integrationID}/connect/oauth/{attemptID}` | 2.4.5 | Verwaltung · Get OAuth attempt status | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/integration/{integrationID}/connect/oauth/{attemptID}/complete` | 2.4.5 | Verwaltung · Complete OAuth connection | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/location` | 2.4.5 | Server-Standardprojekt beim Profilwechsel | Geprüft im Emulator mit 2.4.5 |
| `POST` | `/api/location/reload` | 2.4.5 | Mögliche Folgefunktion · Reload configuration | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/mcp` | 2.4.5 | Verwaltung · List MCP servers | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/mcp/resource` | 2.4.5 | Verwaltung · List MCP resources | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/model` | 2.4.5 | Modellauswahl | Geprüft im Emulator mit 2.4.5 |
| `GET` | `/api/model/default` | 2.4.5 | Anzeige des serverseitigen Standardmodells | Geprüft im Emulator mit 2.4.5 |
| `POST` | `/api/pair` | 2.4.5 | Kopplung und Browser-Anmeldung · Create pairing code | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/permission/request` | 2.4.5 | Mögliche Folgefunktion · List pending permission requests | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/permission/saved` | 2.4.5 | Mögliche Folgefunktion · List saved permissions | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/permission/saved/{id}` | 2.4.5 | Mögliche Folgefunktion · Remove saved permission | Außerhalb des ersten Lieferumfangs |
| `PATCH` | `/api/permission/saved/{id}` | 2.4.5 | Mögliche Folgefunktion · Update saved permission | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/plugin` | 2.4.5 | Verwaltung · List plugins | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/plugin/check` | 2.4.5 | Verwaltung · Check plugin updates | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/plugin/gui` | 2.4.5 | Verwaltung · Read plugin GUI bundle | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/plugin/update` | 2.4.5 | Verwaltung · Update plugins | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/project` | 2.4.5 | Projektauswahl | Geprüft im Emulator mit 2.4.5 |
| `PATCH` | `/api/project/{projectID}` | 2.4.5 | Mögliche Folgefunktion · Update project | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/provider` | 2.4.5 | Verwaltung · List providers | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/provider/{providerID}` | 2.4.5 | Verwaltung · Get provider | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/pty` | 2.4.5 | Bestehende Shell finden | JVM-Test |
| `POST` | `/api/pty` | 2.4.5 | Shell oder OpenCode-TUI starten | TUI im Emulator mit 2.6.7 |
| `DELETE` | `/api/pty/{ptyID}` | 2.4.5 | Terminal beenden | TUI im Emulator mit 2.6.7 |
| `GET` | `/api/pty/{ptyID}` | 2.4.5 | Mögliche Folgefunktion · Get PTY session | Außerhalb des ersten Lieferumfangs |
| `PUT` | `/api/pty/{ptyID}` | 2.4.5 | Terminalgröße anpassen | TUI im Emulator mit 2.6.7 |
| `GET` | `/api/pty/{ptyID}/connect` | 2.4.5 | WebSocket für Terminal und TUI | TUI im Emulator mit 2.6.7 |
| `POST` | `/api/pty/{ptyID}/connect-token` | 2.4.5 | Transportprotokoll · Create PTY WebSocket token | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/reference` | 2.4.5 | Mögliche Folgefunktion · List references | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/rpc/{rpcID}/{method}` | 2.4.5 | Protokoll / Verwaltung · Call a plugin RPC | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/session` | 2.4.5 | Serverweite Sessionliste mit Cursor und Ordnergruppen | Geprüft im Emulator mit 2.6.7 |
| `POST` | `/api/session` | 2.4.5 | Neue Session im gewählten Projekt | Geprüft im Emulator mit 2.4.5 |
| `GET` | `/api/session/active` | 2.4.5 | Aktivitätsanzeige und Wiederabgleich | Geprüft im Emulator mit 2.4.5 |
| `DELETE` | `/api/session/{sessionID}` | 2.4.5 | Mögliche Folgefunktion · Delete session | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/session/{sessionID}` | 2.4.5 | Session-Details und gewähltes Modell / Agent | Geprüft im Emulator mit 2.4.5 |
| `PATCH` | `/api/session/{sessionID}` | 2.4.5 | Mögliche Folgefunktion · Update session | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/agent` | 2.4.5 | Agent wechseln | Geprüft im Emulator mit 2.4.5 |
| `POST` | `/api/session/{sessionID}/background` | 2.4.5 | Mögliche Folgefunktion · Background blocking session tools | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/command` | 2.4.5 | Mögliche Folgefunktion · Run command | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/compact` | 2.4.5 | Mögliche Folgefunktion · Compact session | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/session/{sessionID}/context` | 2.4.5 | Mögliche Folgefunktion · Get session context | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/session/{sessionID}/diff` | 2.4.5 | Dateiliste, Diff-Vorschau und Leseansicht | Geprüft im Emulator mit 2.4.5 |
| `PUT` | `/api/session/{sessionID}/environment` | 2.4.5 | Mögliche Folgefunktion · Set session environment | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/fork` | 2.4.5 | Mögliche Folgefunktion · Fork session | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/session/{sessionID}/form` | 2.4.5 | Offene Rückfragen laden | Geprüft im Emulator mit 2.4.5 |
| `POST` | `/api/session/{sessionID}/form` | 2.4.5 | Mögliche Folgefunktion · Create session form | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/session/{sessionID}/form/{formID}` | 2.4.5 | Rückfrage verwerfen | Geprüft im Emulator mit 2.4.5 |
| `GET` | `/api/session/{sessionID}/form/{formID}` | 2.4.5 | Mögliche Folgefunktion · Get session form | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/form/{formID}/reply` | 2.4.5 | Rückfrage beantworten | Einfachauswahl im Emulator mit 2.4.5 geprüft |
| `POST` | `/api/session/{sessionID}/generate` | 2.4.5 | Mögliche Folgefunktion · Generate text from session context | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/session/{sessionID}/inbox` | 2.4.5 | Mögliche Folgefunktion · List session inbox | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/session/{sessionID}/inbox/{inboxID}` | 2.4.5 | Mögliche Folgefunktion · Cancel inbox input | Außerhalb des ersten Lieferumfangs |
| `PATCH` | `/api/session/{sessionID}/inbox/{inboxID}` | 2.4.5 | Mögliche Folgefunktion · Update inbox item | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/interrupt` | 2.4.5 | Antwort abbrechen | Geprüft im Emulator mit 2.4.5 |
| `GET` | `/api/session/{sessionID}/message` | 2.4.5 | Chatverlauf und Wiederabgleich | Geprüft im Emulator mit 2.4.5 |
| `GET` | `/api/session/{sessionID}/message/{messageID}` | 2.4.5 | Mögliche Folgefunktion · Get session message | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/model` | 2.4.5 | Modell wechseln | Geprüft im Emulator mit 2.4.5 |
| `POST` | `/api/session/{sessionID}/move` | 2.4.5 | Mögliche Folgefunktion · Move session | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/session/{sessionID}/permission` | 2.4.5 | Offene Berechtigungsanfragen laden | Geprüft im Emulator mit 2.4.5 |
| `POST` | `/api/session/{sessionID}/permission` | 2.4.5 | Mögliche Folgefunktion · Create permission request | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/session/{sessionID}/permission/{requestID}` | 2.4.5 | Mögliche Folgefunktion · Get permission request | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/permission/{requestID}/reply` | 2.4.5 | Berechtigungsanfrage beantworten | Einmal erlauben im Emulator mit 2.4.5 geprüft |
| `POST` | `/api/session/{sessionID}/prompt` | 2.4.5 | Prompt senden | Geprüft im Emulator mit 2.4.5 |
| `DELETE` | `/api/session/{sessionID}/revert` | 2.4.5 | Mögliche Folgefunktion · Clear staged revert | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/revert/commit` | 2.4.5 | Mögliche Folgefunktion · Commit staged revert | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/revert/stage` | 2.4.5 | Mögliche Folgefunktion · Stage session revert | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/shell` | 2.4.5 | Mögliche Folgefunktion · Run shell command | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/synthetic` | 2.4.5 | Mögliche Folgefunktion · Add synthetic message | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/session/{sessionID}/view` | 2.4.5 | Mögliche Folgefunktion · View session | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/shell` | 2.4.5 | Mögliche Folgefunktion · List running shell commands | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/shell` | 2.4.5 | Mögliche Folgefunktion · Run shell command | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/shell/{id}` | 2.4.5 | Mögliche Folgefunktion · Remove shell command | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/shell/{id}` | 2.4.5 | Mögliche Folgefunktion · Get shell command | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/shell/{id}/output` | 2.4.5 | Mögliche Folgefunktion · Read shell output | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/skill` | 2.4.5 | Mögliche Folgefunktion · List skills | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/vcs` | 2.4.5 | Mögliche Folgefunktion · VCS info | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/vcs/base` | 2.4.5 | Mögliche Folgefunktion · VCS review base | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/vcs/branch` | 2.4.5 | Mögliche Folgefunktion · VCS branches | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/vcs/diff` | 2.4.5 | Mögliche Folgefunktion · VCS diff | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/vcs/init` | 2.4.5 | Mögliche Folgefunktion · Initialize VCS repository | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/vcs/status` | 2.4.5 | Mögliche Folgefunktion · VCS status | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/websearch` | 2.4.5 | Mögliche Folgefunktion · Search the web | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/websearch/provider` | 2.4.5 | Mögliche Folgefunktion · List web search providers | Außerhalb des ersten Lieferumfangs |
| `DELETE` | `/api/worktree` | 2.4.5 | Verwaltung · Remove worktree | Außerhalb des ersten Lieferumfangs |
| `GET` | `/api/worktree` | 2.4.5 | Verwaltung · List worktrees | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/worktree` | 2.4.5 | Verwaltung · Create worktree | Außerhalb des ersten Lieferumfangs |
| `POST` | `/api/worktree/refresh` | 2.4.5 | Verwaltung · Refresh worktrees | Außerhalb des ersten Lieferumfangs |
| `GET` | `/auth/connect/{code}` | 2.4.5 | Einmallink als JSON einlösen | JVM-Test und API-Test mit 2.6.7 |
| `GET` | `/openapi.json` | 2.4.5 | Maschinenlesbarer Vertrag, Quelle dieser Matrix | Direkt am Server geprüft |
| `GET` | `/api/health` | 2.0.0 | Diagnose früher V2-Versionen, wenn `/api/info` fehlt | Direkt am Server und im HTTP-Vertragstest geprüft |
| `GET` | `/global/health` | V1 | Versionsdiagnose bei fehlendem V2-Informationsendpunkt | App-Pfad vorhanden, Abnahme ausstehend |
