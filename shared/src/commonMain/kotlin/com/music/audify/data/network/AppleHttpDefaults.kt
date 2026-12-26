package com.music.audify.data.network

import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.SendingRequest
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpHeaders

/**
 * Shared HTTP defaults and host-scoped WebDAV authorization for Ktor clients.
 *
 * SendingRequest runs after the final request URL has been resolved and for
 * every send, including redirect hops. DefaultRequest runs too early to read
 * the host of an absolute request URL reliably.
 */
internal fun HttpClientConfig<*>.installAppleHttpDefaults(
    webDavAuthorizationHeaderForHost: (host: String) -> String? = { null },
) {
    // Preserve OkHttp's non-throwing status behavior. Callers decide which
    // response codes are expected for their provider operation.
    expectSuccess = false
    followRedirects = true

    install(HttpTimeout) {
        // Darwin supports socket inactivity timeouts, but Ktor's Darwin engine
        // does not implement connectTimeoutMillis. Do not set a value that would
        // appear to enforce Android's 20-second connect timeout when it cannot.
        // Leave requestTimeout unset so long-lived/streaming responses are not
        // cut off by a whole-request deadline.
        socketTimeoutMillis = APPLE_HTTP_SOCKET_TIMEOUT_MILLIS
    }

    install(createClientPlugin("AppleWebDavAuthorization") {
        on(SendingRequest) { request, _ ->
            if (!request.headers.contains(HttpHeaders.Authorization)) {
                val requestHost = request.url.host.lowercase()
                if (requestHost.isNotBlank()) {
                    webDavAuthorizationHeaderForHost(requestHost)
                        ?.takeIf(String::isNotBlank)
                        ?.let { request.headers.append(HttpHeaders.Authorization, it) }
                }
            }
        }
    })
}

internal const val APPLE_HTTP_SOCKET_TIMEOUT_MILLIS = 30_000L
