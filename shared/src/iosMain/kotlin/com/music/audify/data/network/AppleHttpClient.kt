package com.music.audify.data.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.HttpHeaders

/**
 * Creates the native Apple HTTP transport used by future iOS provider adapters.
 *
 * This is deliberately separate from [com.music.audify.data.Http], which stays
 * in jvmSharedMain and remains the Android/JVM OkHttp source of truth. No
 * provider is switched to this client by adding the transport foundation.
 *
 * The WebDAV callback must return a credential only for the configured server
 * host. It receives the normalized request host; it must not return a global
 * credential. A request's explicit Authorization header always wins.
 */
internal fun createAppleHttpClient(
    webDavAuthorizationHeaderForHost: (host: String) -> String? = { null },
): HttpClient = HttpClient(Darwin) {
    installAppleHttpDefaults(webDavAuthorizationHeaderForHost)

    engine {
        configureSession {
            // Match Android's per-host concurrency budget where NSURLSession
            // exposes an equivalent setting. The OS still owns connection reuse
            // and idle-connection lifetime; there is no OkHttp-style shared pool.
            HTTPMaximumConnectionsPerHost = APPLE_HTTP_MAX_CONNECTIONS_PER_HOST
        }
    }
}

/** Shared configuration seam used by deterministic MockEngine tests. */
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

    defaultRequest {
        // Ktor pre-populates these headers with request-specific headers before
        // applying defaults, so a caller-supplied Authorization header is kept.
        if (!headers.contains(HttpHeaders.Authorization)) {
            val requestHost = url.host.lowercase()
            if (requestHost.isNotBlank()) {
                webDavAuthorizationHeaderForHost(requestHost)
                    ?.takeIf(String::isNotBlank)
                    ?.let { headers.append(HttpHeaders.Authorization, it) }
            }
        }
    }
}

internal const val APPLE_HTTP_SOCKET_TIMEOUT_MILLIS = 30_000L
internal const val APPLE_HTTP_MAX_CONNECTIONS_PER_HOST = 16L
