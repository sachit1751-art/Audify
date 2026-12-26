package com.music.audify.data.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppleHttpClientTest {

    @Test
    fun addsWebDavAuthorizationOnlyWhenTheHostCallbackProvidesIt() = runTest {
        val authorization = captureAuthorization(
            url = "https://dav.example.test/music",
            webDavAuthorizationHeaderForHost = { host ->
                if (host == "dav.example.test") "Basic dXNlcjpwYXNz" else null
            },
        )

        assertEquals("Basic dXNlcjpwYXNz", authorization)
    }

    @Test
    fun preservesAnExplicitRequestAuthorizationHeader() = runTest {
        val authorization = captureAuthorization(
            url = "https://dav.example.test/music",
            webDavAuthorizationHeaderForHost = { "Basic from-settings" },
            explicitAuthorization = "Bearer request-token",
        )

        assertEquals("Bearer request-token", authorization)
    }

    @Test
    fun doesNotAddWebDavCredentialsForAnUnconfiguredHost() = runTest {
        val authorization = captureAuthorization(
            url = "https://unrelated.example.test/music",
            webDavAuthorizationHeaderForHost = { host ->
                if (host == "dav.example.test") "Basic dXNlcjpwYXNz" else null
            },
        )

        assertNull(authorization)
    }

    @Test
    fun doesNotForwardWebDavCredentialsToAnUnrelatedRedirectHost() = runTest {
        val requests = mutableListOf<Pair<String, String?>>()
        val engine = MockEngine { request ->
            requests += request.url.host to request.headers[HttpHeaders.Authorization]
            if (request.url.host == "dav.example.test") {
                respond(
                    content = ByteReadChannel(""),
                    status = HttpStatusCode.Found,
                    headers = headersOf(HttpHeaders.Location, "https://other.example.test/redirected"),
                )
            } else {
                respond(content = ByteReadChannel("ok"), status = HttpStatusCode.OK)
            }
        }
        val client = HttpClient(engine) {
            installAppleHttpDefaults { host ->
                if (host == "dav.example.test") "Basic dXNlcjpwYXNz" else null
            }
        }

        try {
            client.get("https://dav.example.test/music")
        } finally {
            client.close()
        }

        assertEquals(
            listOf(
                "dav.example.test" to "Basic dXNlcjpwYXNz",
                "other.example.test" to null,
            ),
            requests,
        )
    }

    private suspend fun captureAuthorization(
        url: String,
        webDavAuthorizationHeaderForHost: (host: String) -> String?,
        explicitAuthorization: String? = null,
    ): String? {
        var capturedAuthorization: String? = null
        val engine = MockEngine { request ->
            capturedAuthorization = request.headers[HttpHeaders.Authorization]
            respond(
                content = ByteReadChannel("ok"),
                status = HttpStatusCode.OK,
            )
        }
        val client = HttpClient(engine) {
            installAppleHttpDefaults(webDavAuthorizationHeaderForHost)
        }

        try {
            client.get(url) {
                explicitAuthorization?.let { header(HttpHeaders.Authorization, it) }
            }
        } finally {
            client.close()
        }

        return capturedAuthorization
    }
}
