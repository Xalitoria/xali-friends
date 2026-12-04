import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import mc.xalitoria.friends.paper.data.config.MainConfig.Webhooks
import mc.xalitoria.friends.paper.data.config.MainConfig.Webhooks.Auth
import mc.xalitoria.friends.paper.data.config.MainConfig.Webhooks.AuthType
import mc.xalitoria.friends.paper.data.config.MainConfig.Webhooks.Format
import mc.xalitoria.friends.paper.webhook.HttpWebhookTransport
import mc.xalitoria.friends.paper.webhook.IncomingActionRequest
import mc.xalitoria.friends.paper.webhook.IncomingActionResponse
import mc.xalitoria.friends.paper.webhook.IncomingWebhookHandler
import mc.xalitoria.friends.paper.webhook.IncomingWebhookServer
import mc.xalitoria.friends.paper.webhook.WebhookAuth
import mc.xalitoria.friends.paper.webhook.WebhookDispatcher
import mc.xalitoria.friends.paper.webhook.WebhookReply
import mc.xalitoria.friends.paper.webhook.WebhookTransport
import java.net.Socket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebhookTest {
    private val logger = Logger.getLogger("WebhookTest")

    @Test
    fun `auth builds and verifies bearer, custom header, basic, and hmac-sha256 credentials`() {
        val body = """{"action":"reload"}"""
        val now = 1_700_000_000_000L

        val bearer = Auth(type = AuthType.BEARER, token = "tok-123")
        val bearerHeaders = WebhookAuth.headersFor(bearer, body, now)
        assertEquals("Bearer tok-123", bearerHeaders["Authorization"])
        assertTrue(WebhookAuth.verify(bearer, bearerHeaders::get, body, nowMillis = now))
        assertFalse(WebhookAuth.verify(bearer, { "Bearer wrong" }, body, nowMillis = now))

        val header = Auth(type = AuthType.HEADER, headerName = "X-Custom-Key", token = "secret-key")
        val customHeaders = WebhookAuth.headersFor(header, body, now)
        assertEquals("secret-key", customHeaders["X-Custom-Key"])
        assertTrue(WebhookAuth.verify(header, customHeaders::get, body, nowMillis = now))
        assertFalse(WebhookAuth.verify(header, { "other" }, body, nowMillis = now))

        val basic = Auth(type = AuthType.BASIC, username = "bot", password = "pw")
        val basicHeaders = WebhookAuth.headersFor(basic, body, now)
        assertTrue(basicHeaders.getValue("Authorization").startsWith("Basic "))
        assertTrue(WebhookAuth.verify(basic, basicHeaders::get, body, nowMillis = now))

        val hmac = Auth(type = AuthType.HMAC_SHA256, secret = "s3cr3t")
        val hmacHeaders = WebhookAuth.headersFor(hmac, body, now)
        assertTrue(hmacHeaders.getValue(WebhookAuth.HEADER_SIGNATURE).startsWith("sha256="))
        assertTrue(WebhookAuth.verify(hmac, hmacHeaders::get, body, maxSkewSeconds = 60, nowMillis = now + 30_000))
        assertFalse(WebhookAuth.verify(hmac, hmacHeaders::get, body, maxSkewSeconds = 60, nowMillis = now + 90_000), "expired timestamp")
        assertFalse(WebhookAuth.verify(hmac, hmacHeaders::get, """{"action":"tampered"}""", maxSkewSeconds = 60, nowMillis = now), "tampered body")

        assertFalse(WebhookAuth.verify(Auth(type = AuthType.NONE), { null }, body), "NONE is never accepted for incoming")
        assertFalse("s3cr3t" in hmac.toString(), "toString must never leak secrets")
    }

    @Test
    fun `outgoing dispatcher formats json and discord embeds, filters events, and retries 429 and 5xx`() = runBlocking<Unit> {
        val received = CopyOnWriteArrayList<Pair<Map<String, String>, String>>()
        val calls = AtomicInteger(0)
        val transport = WebhookTransport { _, headers, body, _ ->
            val attempt = calls.incrementAndGet()
            received.add(headers to body)
            when (attempt) {
                1 -> WebhookReply(429, retryAfterMillis = 50)
                2 -> WebhookReply(502)
                else -> WebhookReply(204)
            }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val cfg = Webhooks.Outgoing(
                enabled = true,
                url = "https://example.test/hook",
                format = Format.DISCORD,
                auth = Auth(type = AuthType.HMAC_SHA256, secret = "hook-secret"),
                events = ["request_accepted"],
                maxRetries = 3,
            )
            WebhookDispatcher(cfg, scope, logger, transport).use { dispatcher ->
                dispatcher.start()
                dispatcher.emit("request_sent", "u1", "Alice", "u2", "Bob") // filtered out
                dispatcher.emit("request_accepted", "u1", "Alice", "u2", "Bob")
                repeat(40) {
                    if (calls.get() >= 3) return@repeat
                    delay(50)
                }
            }
            assertEquals(3, calls.get(), "should retry 429 and 502 then succeed on attempt 3")
            val [headers, body] = received.last()
            assertTrue("XaliFriends: Request accepted" in body, body)
            assertTrue(WebhookAuth.verify(cfg.auth, headers::get, body))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `incoming webhook server requires auth and serves profile and action endpoints`() {
        val noAuthServer = IncomingWebhookServer(
            Webhooks.Incoming(enabled = true, host = "127.0.0.1", port = 0, auth = Auth(type = AuthType.NONE)),
            object : IncomingWebhookHandler {
                override suspend fun profile(player: String) = null
                override suspend fun action(request: IncomingActionRequest) = IncomingActionResponse(true, "ok")
            },
            logger,
        )
        assertFalse(noAuthServer.start(), "must refuse to start with AuthType.NONE")

        val actions = CopyOnWriteArrayList<IncomingActionRequest>()
        val auth = Auth(type = AuthType.HMAC_SHA256, secret = "incoming-secret")
        val server = IncomingWebhookServer(
            Webhooks.Incoming(enabled = true, host = "127.0.0.1", port = 0, auth = auth),
            object : IncomingWebhookHandler {
                override suspend fun profile(player: String) =
                    if (player == "Alice") """{"ok":true,"name":"Alice"}""" else null

                override suspend fun action(request: IncomingActionRequest): IncomingActionResponse {
                    actions.add(request)
                    return IncomingActionResponse(true, "done:${request.action}")
                }
            },
            logger,
        )
        assertTrue(server.start())
        try {
            val base = "http://127.0.0.1:${server.boundPort}"
            val client = HttpClient.newHttpClient()

            val health = client.send(HttpRequest.newBuilder(URI.create("$base/health")).GET().build(), HttpResponse.BodyHandlers.ofString())
            assertEquals(200, health.statusCode())

            val unauth = client.send(HttpRequest.newBuilder(URI.create("$base/friends/profile?player=Alice")).GET().build(), HttpResponse.BodyHandlers.ofString())
            assertEquals(401, unauth.statusCode())

            val profileTarget = "/friends/profile?player=Alice"
            val profileHeaders = WebhookAuth.headersForRequest(auth, "GET", profileTarget)
            val profileReq = HttpRequest.newBuilder(URI.create("$base$profileTarget")).GET()
                .apply { profileHeaders.forEach { [k, v] -> header(k, v) } }.build()
            val profileRes = client.send(profileReq, HttpResponse.BodyHandlers.ofString())
            assertEquals(200, profileRes.statusCode())
            assertTrue("\"Alice\"" in profileRes.body())

            // Reusing Alice's HMAC signature against a different query parameter must be rejected (401).
            val tamperedReq = HttpRequest.newBuilder(URI.create("$base/friends/profile?player=Nobody")).GET()
                .apply { profileHeaders.forEach { [k, v] -> header(k, v) } }.build()
            assertEquals(401, client.send(tamperedReq, HttpResponse.BodyHandlers.ofString()).statusCode())

            val missingTarget = "/friends/profile?player=Nobody"
            val missingHeaders = WebhookAuth.headersForRequest(auth, "GET", missingTarget)
            val missingReq = HttpRequest.newBuilder(URI.create("$base$missingTarget")).GET()
                .apply { missingHeaders.forEach { [k, v] -> header(k, v) } }.build()
            assertEquals(404, client.send(missingReq, HttpResponse.BodyHandlers.ofString()).statusCode())

            val actionBody = """{"action":"toggle","actor":"Alice","setting":"notifs"}"""
            val actionHeaders = WebhookAuth.headersForRequest(auth, "POST", "/friends/action", actionBody)
            val actionReq = HttpRequest.newBuilder(URI.create("$base/friends/action"))
                .POST(HttpRequest.BodyPublishers.ofString(actionBody))
                .apply { actionHeaders.forEach { [k, v] -> header(k, v) } }.build()
            val actionRes = client.send(actionReq, HttpResponse.BodyHandlers.ofString())
            assertEquals(200, actionRes.statusCode())
            assertEquals("toggle", actions.single().action)
            assertEquals("notifs", actions.single().setting)

            // Trailing empty query delimiter `?` on the wire must be preserved in the signed target (400 missing param, not 401).
            val emptyQueryTarget = "/friends/profile?"
            val emptyQueryHeaders = WebhookAuth.headersForRequest(auth, "GET", emptyQueryTarget)
            Socket("127.0.0.1", server.boundPort).use { socket ->
                socket.soTimeout = 2_000
                val wire = buildString {
                    append("GET ").append(emptyQueryTarget).append(" HTTP/1.1\r\n")
                    append("Host: localhost\r\n")
                    emptyQueryHeaders.forEach { [k, v] -> append(k).append(": ").append(v).append("\r\n") }
                    append("\r\n")
                }
                socket.getOutputStream().write(wire.toByteArray(Charsets.US_ASCII))
                socket.getOutputStream().flush()
                val statusLine = socket.getInputStream().bufferedReader().readLine().orEmpty()
                assertTrue("400" in statusLine, "expected HTTP 400 (authenticated, missing player), got: $statusLine")
            }
        } finally {
            server.close()
        }
    }

    @Test
    fun `uri validation, retry-after parsing, and 429 cooldown across payloads behave safely`() = runBlocking<Unit> {
        // URI validation parses once, trims whitespace, and requires a host.
        assertEquals(URI("https://example.test/hook"), WebhookDispatcher.parseEndpointUri("  https://example.test/hook  ", allowHttp = false))
        assertNull(WebhookDispatcher.parseEndpointUri("https:///no-host", allowHttp = false))
        assertNull(WebhookDispatcher.parseEndpointUri("http://example.test/hook", allowHttp = false))
        assertNotNull(WebhookDispatcher.parseEndpointUri("http://127.0.0.1:8080/hook", allowHttp = true))

        // Retry-After supports both numeric seconds (without clamping 120s to 60s) and RFC 1123 HTTP-date.
        val now = 1_700_000_000_000L
        assertEquals(120_000L, HttpWebhookTransport.parseRetryAfterMillis("120", now))
        val futureDate = DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(now + 90_000L), ZoneOffset.UTC))
        assertEquals(90_000L, HttpWebhookTransport.parseRetryAfterMillis(futureDate, now))

        // 429 cooldown persists onto the next queued payload even when maxRetries == 0.
        val timestamps = CopyOnWriteArrayList<Long>()
        val transport = WebhookTransport { _, _, _, _ ->
            timestamps.add(System.currentTimeMillis())
            if (timestamps.size == 1) WebhookReply(429, retryAfterMillis = 250L) else WebhookReply(204)
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val cfg = Webhooks.Outgoing(enabled = true, url = "https://example.test/hook", maxRetries = 0)
            WebhookDispatcher(cfg, scope, logger, transport).use { dispatcher ->
                dispatcher.start()
                dispatcher.emit("request_sent", "u1", "Alice")
                dispatcher.emit("request_sent", "u2", "Bob")
                repeat(40) {
                    if (timestamps.size >= 2) return@repeat
                    delay(50)
                }
            }
            assertEquals(2, timestamps.size)
            assertTrue(timestamps[1] - timestamps[0] >= 200L, "second payload must respect 429 cooldown from first payload")
        } finally {
            scope.cancel()
        }

        // Long Retry-After (e.g. 2 hours = 7200s) must keep blocking subsequent payloads for the full window, not cap at 1 hour.
        var fakeNow = 1_700_000_000_000L
        val longCalls = AtomicInteger(0)
        val longTransport = WebhookTransport { _, _, _, _ ->
            if (longCalls.incrementAndGet() == 1) WebhookReply(429, retryAfterMillis = 7_200_000L) else WebhookReply(204)
        }
        val longScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val cfg = Webhooks.Outgoing(enabled = true, url = "https://example.test/hook", maxRetries = 1)
            WebhookDispatcher(cfg, longScope, logger, longTransport, clock = { fakeNow }).use { dispatcher ->
                dispatcher.start()
                dispatcher.emit("request_sent", "u1", "Alice")
                repeat(40) {
                    if (longCalls.get() >= 1) return@repeat
                    delay(20)
                }
                assertEquals(1, longCalls.get())
                // Advance 90 minutes (past 1h, still within 2h Retry-After): second event must be dropped, not sent.
                fakeNow += 5_400_000L
                dispatcher.emit("request_sent", "u2", "Bob")
                delay(150)
                assertEquals(1, longCalls.get(), "event sent 90m into a 2h Retry-After must still be rate-limited")
                // Advance past the full 2h window: third event succeeds.
                fakeNow += 1_800_001L
                dispatcher.emit("request_sent", "u3", "Carol")
                repeat(40) {
                    if (longCalls.get() >= 2) return@repeat
                    delay(20)
                }
                assertEquals(2, longCalls.get(), "event after full 2h Retry-After must be delivered")
            }
        } finally {
            longScope.cancel()
        }
    }

    @Test
    fun `stalled incoming request body times out without blocking concurrent requests or draining`() {
        val auth = Auth(type = AuthType.HMAC_SHA256, secret = "s3cr3t")
        val actions = CopyOnWriteArrayList<IncomingActionRequest>()
        val server = IncomingWebhookServer(
            Webhooks.Incoming(enabled = true, host = "127.0.0.1", port = 0, auth = auth),
            object : IncomingWebhookHandler {
                override suspend fun profile(player: String) = null
                override suspend fun action(request: IncomingActionRequest): IncomingActionResponse {
                    actions.add(request)
                    return IncomingActionResponse(true, "ok")
                }
            },
            logger,
            bodyReadTimeoutMillis = 400L,
        )
        assertTrue(server.start())
        try {
            // Keep the stalled client socket open while another POST finishes concurrently well before the timeout.
            val stalled = Socket("127.0.0.1", server.boundPort)
            try {
                stalled.soTimeout = 2_000
                val out = stalled.getOutputStream()
                // Claim a 100-byte body but send nothing to simulate a stalled upload that never closes its socket.
                out.write("POST /friends/action HTTP/1.1\r\nHost: localhost\r\nContent-Length: 100\r\n\r\n".toByteArray())
                out.flush()

                // A concurrent valid POST must run on another worker immediately rather than queueing behind the slow read.
                val startFast = System.nanoTime()
                val actionBody = """{"action":"toggle","actor":"Alice","setting":"notifs"}"""
                val actionHeaders = WebhookAuth.headersForRequest(auth, "POST", "/friends/action", actionBody)
                val fastRes = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:${server.boundPort}/friends/action"))
                        .POST(HttpRequest.BodyPublishers.ofString(actionBody))
                        .apply { actionHeaders.forEach { [k, v] -> header(k, v) } }.build(),
                    HttpResponse.BodyHandlers.ofString(),
                )
                val fastElapsedMs = (System.nanoTime() - startFast) / 1_000_000L
                assertEquals(200, fastRes.statusCode())
                assertTrue(fastElapsedMs < 350L, "concurrent valid POST should not wait for stalled upload (took ${fastElapsedMs}ms)")

                // Now verify the stalled connection gets HTTP 408 and the server closes its side without draining.
                val reader = stalled.getInputStream().bufferedReader()
                val response = reader.readLine().orEmpty()
                assertTrue("408" in response, "expected HTTP 408 timeout response, got: $response")
                while (reader.readLine() != null) { /* wait for server EOF */ }
            } finally {
                stalled.close()
            }

            val health = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:${server.boundPort}/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString(),
            )
            assertEquals(200, health.statusCode())
        } finally {
            server.close()
        }
    }
}
