package dev.openfold

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Credentials
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Path.Companion.toPath
import org.junit.Assert.*
import org.junit.Test

class OpenCodeTest {
    @Test fun cliQrBuildsTheSameLinkAsManualEntry() {
        val host = "https://desktop.example.ts.net"
        val qr = """{"code":"abc_123-xyz","urls":["$host"]}"""
        assertEquals(address("$host/auth/connect/abc_123-xyz"), scannedPairing(qr))
        val multiple = """{"code":"abc","urls":["http://localhost:1234","$host/team/"]}"""
        assertEquals(address("$host/team/auth/connect/abc"), scannedPairing(multiple))
        assertNull(scannedPairing(qr.replace("abc_123-xyz", "../other")))
        assertNull(scannedPairing(qr.replace("https:", "http:")))
        assertNull(scannedPairing("""{"code":"abc","urls":[]}"""))
        assertNull(scannedPairing("{"))
    }

    @Test fun scanRequiresHttpsPairingLink() {
        val host = "https://desktop.example.ts.net"
        val path = "/auth/connect/sample_code-123"
        assertEquals(address(host), scannedPairing(host + path)?.let(::pairingBase))
        for (invalid in listOf(host, "http://localhost$path", "$host$path/extra", "$host$path?redirect=x", "hello")) {
            assertNull(scannedPairing(invalid))
        }
        assertEquals(Failure.Gateway, OpenCode.failure(HttpFailure(502)))
    }

    @Test fun draggingReservesChatAndLeavesOppositePaneAlone() {
        val initial = PaneShares(.25f, .125f)
        assertEquals(PaneShares(.875f, .125f), initial.move(true, 2f))
        assertEquals(PaneShares(.25f, .75f), initial.move(false, -2f))
        assertEquals(PaneShares(0f, 0f), initial.move(true, -1f).move(false, 1f))
    }

    @Test fun redeemLinkOnceWithoutExistingCredentials() = withServer { server, api ->
        val link = address(server.url("/code/team/auth/connect/sample_code-123").toString())
        assertEquals(server.url("/code/team/"), pairingBase(link))
        server.enqueue(response("""{"token":"test-token"}"""))
        assertEquals("test-token", api.pair(link))
        val request = server.takeRequest()
        assertEquals("/code/team/auth/connect/sample_code-123", request.path)
        assertEquals("application/json", request.getHeader("Accept"))
        assertNull(request.getHeader("Authorization"))
        assertNull(pairingBase(server.url("/code/team/")))
    }

    @Test fun serverCatalogIncludesAllFoldersAndArchiveAcrossPages() = withServer { server, api ->
        val first = """{"id":"a","title":"Plan","location":{"directory":"/a/src"}}"""
        server.enqueue(response("""{"data":[$first],"cursor":{"next":"next"}}"""))
        server.enqueue(response("""{"data":[$first,{"id":"b","parentID":"a","time":{"archived":3},"location":{"directory":"/b/src"}}],"cursor":{}}"""))
        val sessions = api.sessions()
        assertEquals("/code/team/api/session", server.takeRequest().path)
        assertEquals("/code/team/api/session?cursor=next", server.takeRequest().path)
        assertEquals(listOf("a", "b"), sessions.map(Session::id))
        assertEquals(listOf("/a/src", "/b/src"), sessionGroups(sessions, "").keys.toList())
        assertEquals(setOf("/a/src"), sessionGroups(sessions, "PLAN").keys)
        assertEquals("a", sessionGroups(sessions, "/b").values.single().single().parentID)
        assertNotNull(sessions.last().time?.archived)
    }

    @Test fun joinDuringStreamingAndIgnoreOtherSessions() {
        val event = ServerEvent("e", "session.text.delta", data = json.parseToJsonElement(
            """{"sessionID":"s","assistantMessageID":"m","ordinal":0,"delta":" world"}"""
        ) as kotlinx.serialization.json.JsonObject)
        val message = Message("m", "assistant", content = listOf(MessagePart("text", "Hello")))
        val state = WorkspaceState(session = Session("s", location = Location("/work")), messages = listOf(message))
        assertEquals("Hello world", state.withStreamPart(event).live["m"]?.get(0)?.text)
        assertTrue(state.copy(session = state.session!!.copy(id = "other")).withStreamPart(event).live.isEmpty())
        assertTrue(state.copy(messages = listOf(message.copy(time = MessageTime(9.0)))).withStreamPart(event).live.isEmpty())
    }

    @Test fun windowsTuiUsesLocalServiceAndOnlySafeSessionIds() = withServer { server, api ->
        val session = Session("ses_demo", location = Location("C:\\Work Space"))
        server.enqueue(response("""{"data":{"id":"pty_1","cwd":"C:\\Work Space","title":"TUI","status":"running"}}"""))
        api.openTerminal(session, tui = true)
        val request = server.takeRequest()
        assertTrue(request.path!!.startsWith("/code/team/api/pty?"))
        val payload = request.body.readUtf8()
        assertTrue(payload.contains(""""command":"cmd.exe""""))
        assertTrue(payload.contains(""""args":["/d","/c","opencode","--session","ses_demo"]"""))
        assertFalse(payload.contains("secret"))
        val failure = runCatching { api.openTerminal(session.copy(id = "ses_bad&echo"), true) }.exceptionOrNull()
        assertTrue(failure is ApiFailure)
        assertEquals(1, server.requestCount)
    }

    @Test fun tuiUsesServerLocalAddressAndSeparateArguments() = withServer { server, api ->
        server.enqueue(response("""{"version":"2.6.7","pid":1,"urls":["http://0.0.0.0:4096"],"paths":{"tmp":"/tmp"}}"""))
        server.enqueue(response("""{"data":{"id":"pty_1","cwd":"/my work","title":"TUI","status":"running"}}"""))
        api.openTerminal(Session("ses_demo", location = Location("/my work")), tui = true)
        assertEquals("/code/team/api/info", server.takeRequest().path)
        val payload = server.takeRequest().body.readUtf8()
        assertTrue(payload.contains(""""args":["--server","http://127.0.0.1:4096","--session","ses_demo"]"""))
        assertFalse(payload.contains("secret"))
    }

    @Test fun bareAddressAndEncodedPrefix() {
        assertEquals("https://server.example:4096/team%20one/", address("server.example:4096/team%20one").toString())
        assertEquals("http://[::1]:4096/", address("http://[::1]:4096").toString())
        for (invalid in listOf("", "https://user:pass@server.example", "https://server.example?a=b",
            "https://server.example/#anchor", "ftp://server.example", "bad host")) {
            assertThrows(ApiFailure::class.java) { address(invalid) }
        }
    }

    @Test fun authenticatedInfoPreservesPrefixAndRefusesRedirects() = withServer { server, api ->
        server.enqueue(response("""{"version":"2.4.5","pid":42,"urls":[],"paths":{"tmp":"/tmp"}}"""))
        assertEquals("2.4.5", api.info().version)
        val request = server.takeRequest()
        assertEquals("/code/team/api/info", request.path)
        assertEquals(Credentials.basic("opencode", "secret"), request.getHeader("Authorization"))

        MockWebServer().use { redirect ->
            server.enqueue(MockResponse().setResponseCode(307).setHeader("Location", redirect.url("/other")))
            assertEquals(307, assertThrows(HttpFailure::class.java) { runBlocking { api.info() } }.status)
            assertEquals(0, redirect.requestCount)
        }
    }

    @Test fun diagnosesOldOpenCodeAndForeignServices() = withServer { server, api ->
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(response("""{"healthy":true,"version":"2.0.0","pid":42}"""))
        assertEquals(Failure.Version, assertThrows(ApiFailure::class.java) { runBlocking { api.info() } }.kind)
        assertEquals("/code/team/api/info", server.takeRequest().path)
        assertEquals("/code/team/api/health", server.takeRequest().path)

        server.enqueue(response("<html>Another app</html>"))
        assertEquals(Failure.Response, assertThrows(ApiFailure::class.java) { runBlocking { api.info() } }.kind)
        server.enqueue(MockResponse().setResponseCode(401))
        val error = assertThrows(HttpFailure::class.java) { runBlocking { api.info() } }
        assertEquals(Failure.Auth, OpenCode.failure(error))
    }

    @Test fun listsSessionsAcrossCursorPages() = withServer { server, api ->
        server.enqueue(response("""{"data":[{"id":"ses_1","location":{"directory":"/work"}}],"cursor":{"next":"a+b"}}"""))
        server.enqueue(response("""{"data":[{"id":"ses_2","location":{"directory":"/work"}}],"cursor":{"next":"empty"}}"""))
        server.enqueue(response("""{"data":[],"cursor":{"next":null}}"""))
        assertEquals(listOf("ses_1", "ses_2"), api.sessions("project-a").map(Session::id))
        assertEquals("/code/team/api/session?project=project-a", server.takeRequest().path)
        assertEquals("/code/team/api/session?cursor=a%2Bb", server.takeRequest().path)
        assertEquals("/code/team/api/session?cursor=empty", server.takeRequest().path)
    }

    @Test fun promptUsesV2ContractAndIsNotRetriedAfterFailure() = withServer { server, api ->
        server.enqueue(MockResponse().setResponseCode(503))
        assertThrows(HttpFailure::class.java) { runBlocking { api.prompt("ses_123", "hello") } }
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/code/team/api/session/ses_123/prompt", request.path)
        assertEquals("""{"text":"hello"}""", request.body.readUtf8())
        assertEquals(1, server.requestCount)
    }

    @Test fun parsesServerSentEventsAtConfiguredEndpoint() = withServer { server, api ->
        server.enqueue(MockResponse().setHeader("Content-Type", "text/event-stream").setBody(
            "data: {\"id\":\"evt_1\",\"type\":\"session.text.delta\",\"data\":{\"sessionID\":\"ses_123\",\"delta\":\"hello\"}}\n\n"
        ))
        val event = withTimeout(3_000) { api.events().first() }
        assertEquals("session.text.delta", event.type)
        assertEquals("hello", event.field("delta"))
        assertEquals("/code/team/api/event", server.takeRequest().path)
    }

    @Test fun readsStreamingToolInputAndFallsBackToCompletedPatch() = withServer { server, api ->
        server.enqueue(response("""
            {"data":[
              {"id":"msg_1","type":"user","text":"Create hello.py"},
              {"id":"msg_2","type":"assistant","content":[
                {"type":"tool","name":"patch","state":{"status":"streaming","input":"partial arguments"}},
                {"type":"tool","name":"patch","state":{"status":"completed","input":{},
                  "metadata":{"files":[
                    {"file":"hello.py","patch":"@@ -0,0 +1 @@\n+print('hello')","status":"added","additions":1,"deletions":0}
                  ]}}}
              ]}
            ],"cursor":{}}
        """.trimIndent()))
        server.enqueue(response("""{"data":[]}"""))
        val messages = api.messages("ses_123")
        assertEquals(kotlinx.serialization.json.JsonPrimitive("partial arguments"), messages.last().content.first().state?.input)
        val diff = api.diffs("ses_123", messages).single()
        assertEquals("hello.py", diff.file)
        assertEquals("added", diff.status)
        assertEquals("+print('hello')", diffLines(diff.patch).last().text)
        assertTrue(diff.fromToolLog)

        server.enqueue(response("""{"data":[{"file":"snapshot.py","patch":"","status":"modified","additions":0,"deletions":0}]}"""))
        val snapshot = api.diffs("ses_123", messages).single()
        assertEquals("snapshot.py", snapshot.file)
        assertFalse(snapshot.fromToolLog)
    }

    @Test fun listsThinkingVariantsAndSendsSelectedVariantWithItsModel() = withServer { server, api ->
        server.enqueue(response("""
            {"data":[
              {"id":"reasoner","providerID":"provider","name":"Reasoner",
               "variants":[{"id":"low","settings":{}},{"id":"high","settings":{"reasoningEffort":"high"}}]},
              {"id":"plain","providerID":"provider","name":"Plain"}
            ]}
        """.trimIndent()))
        server.enqueue(response("{}"))
        server.enqueue(response("{}"))
        val models = api.models("/work")
        assertEquals(listOf("low", "high"), models.first().variants.map(ModelVariant::id))
        assertTrue(models.last().variants.isEmpty())
        api.selectModel("ses_123", models.first().ref.copy(variant = "high"))
        api.selectModel("ses_123", models.first().ref.copy(variant = "default"))
        assertEquals("/code/team/api/model?location%5Bdirectory%5D=%2Fwork", server.takeRequest().path)
        val thinking = server.takeRequest()
        assertEquals("/code/team/api/session/ses_123/model", thinking.path)
        assertEquals("""{"model":{"id":"reasoner","providerID":"provider","variant":"high"}}""", thinking.body.readUtf8())
        assertEquals("""{"model":{"id":"reasoner","providerID":"provider","variant":"default"}}""", server.takeRequest().body.readUtf8())
    }

    @Test fun retriesFolderListingAfterAConnectionDrops() = withServer { server, _ ->
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        server.enqueue(response("""{"data":[{"path":"child/","type":"directory"}]}"""))
        val root = "/srv/project".toPath()
        val directApi = OpenCode(server.url("/code/team/").newBuilder().host("127.0.0.1").build(), "secret")
        assertEquals(listOf(ServerFolder("child", "/srv/project/child")), directApi.folders(root, root))
        repeat(2) {
            assertEquals("/code/team/api/fs/list?location%5Bdirectory%5D=%2Fsrv%2Fproject", server.takeRequest().path)
        }
    }

    @Test fun browsesServerFoldersAndCreatesSessionAtChosenPath() = withServer { server, api ->
        server.enqueue(response("""
            {"data":[{"path":"../other/Workspace/","type":"directory"},
                     {"path":"../other/alpha/","type":"directory"},
                     {"path":"../other/file.txt","type":"file"}]}
        """.trimIndent()))
        server.enqueue(response("""{"data":{"id":"ses_123","location":{"directory":"/srv/other/Workspace"}}}"""))
        val folders = api.folders("/srv/project".toPath(), "/srv/other".toPath())
        assertEquals(listOf("alpha", "Workspace"), folders.map(ServerFolder::name))
        val selected = folders.last().path
        assertEquals("/srv/other/Workspace", api.create(selected).location.directory)
        assertEquals("/code/team/api/fs/list?location%5Bdirectory%5D=%2Fsrv%2Fproject&path=%2Fsrv%2Fother", server.takeRequest().path)
        val creation = server.takeRequest()
        assertEquals("POST", creation.method)
        assertEquals("""{"location":{"directory":"/srv/other/Workspace"}}""", creation.body.readUtf8())
    }

    @Test fun opensServerDefaultShellInSessionFolderAndReusesRunningTerminal() = withServer { server, api ->
        val session = Session("ses_123", location = Location("C:\\Work Space"))
        val terminal = """{"id":"pty_123","title":"OpenFold ses_123","cwd":"C:\\Work Space","status":"running"}"""
        server.enqueue(response("""{"data":[]}"""))
        server.enqueue(response("""{"data":$terminal}"""))
        server.enqueue(response("""{"data":[$terminal]}"""))

        assertEquals("pty_123", api.openTerminal(session).id)
        assertEquals("pty_123", api.openTerminal(session).id)
        assertEquals("GET", server.takeRequest().method)
        val creation = server.takeRequest()
        assertEquals("POST", creation.method)
        assertEquals("/code/team/api/pty?location%5Bdirectory%5D=C%3A%5CWork%20Space", creation.path)
        assertEquals("""{"cwd":"C:\\Work Space","title":"OpenFold ses_123"}""", creation.body.readUtf8())
        assertEquals("GET", server.takeRequest().method)
        assertEquals(3, server.requestCount)
    }

    @Test fun executesListedSlashCommandWithArguments() = withServer { server, api ->
        server.enqueue(response("""{"data":[{"name":"review","description":"Review changes"}]}"""))
        server.enqueue(MockResponse().setResponseCode(204))
        val input = slashInput("/review branch feature/test")!!
        assertEquals(listOf("review"), api.commands("/work").map(SlashCommand::name))
        api.command("ses_123", input.name, input.arguments)
        assertNull(slashInput("/work/file"))
        assertEquals("/code/team/api/command?location%5Bdirectory%5D=%2Fwork", server.takeRequest().path)
        val command = server.takeRequest()
        assertEquals("/code/team/api/session/ses_123/command", command.path)
        assertEquals("""{"name":"review","text":"branch feature/test"}""", command.body.readUtf8())
    }

    @Test fun supportsProviderKeyAndOAuthCodeAgainstTheCurrentWorkspace() = withServer { server, api ->
        server.enqueue(response("""{"data":[{"id":"openai","name":"OpenAI","methods":[{"type":"key"},{"id":"device","type":"oauth","label":"Device login"}]}]}"""))
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(response("""{"data":{"attemptID":"oauth-123","mode":"code","url":"https://example.com"}}"""))
        server.enqueue(MockResponse().setResponseCode(204))
        val integration = api.integrations("/work").single()
        assertNull(api.connectProvider("/work", integration.id, integration.methods.first(), body(), "fixture-key"))
        val attempt = api.connectProvider("/work", integration.id, integration.methods.last(), body(), "")!!
        api.completeProvider("/work", integration.id, attempt.attemptID, "fixture-code")
        assertEquals("/code/team/api/integration?location%5Bdirectory%5D=%2Fwork", server.takeRequest().path)
        val key = server.takeRequest()
        assertTrue(key.path.orEmpty().contains("/integration/openai/connect/key?"))
        assertEquals("""{"key":"fixture-key","answer":{}}""", key.body.readUtf8())
        assertEquals("""{"methodID":"device","answer":{}}""", server.takeRequest().body.readUtf8())
        val complete = server.takeRequest()
        assertTrue(complete.path.orEmpty().contains("/connect/oauth/oauth-123/complete?"))
        assertEquals("""{"code":"fixture-code"}""", complete.body.readUtf8())
    }

    @Test fun diffLineNumbersRespectHunkCoordinates() {
        val lines = diffLines("--- a/test\n+++ b/test\n@@ -12,2 +20,2 @@\n before\n-old\n+new\n\\ No newline at end of file")
        assertEquals(DiffLine(12, 20, " before", ' '), lines[3])
        assertEquals(DiffLine(13, null, "−old", '-'), lines[4])
        assertEquals(DiffLine(null, 21, "+new", '+'), lines[5])
        assertNull(lines[6].new)
    }

    private fun response(payload: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(payload)

    private fun withServer(block: suspend (MockWebServer, OpenCode) -> Unit) {
        MockWebServer().use { server ->
            runBlocking { block(server, OpenCode(server.url("/code/team/"), "secret")) }
        }
    }
}
