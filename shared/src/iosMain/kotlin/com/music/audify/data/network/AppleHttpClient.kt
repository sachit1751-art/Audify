package com.music.audify.data.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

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

internal const val APPLE_HTTP_MAX_CONNECTIONS_PER_HOST = 16L
