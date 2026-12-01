package com.devpulse.data.remote

import com.devpulse.data.local.AccountStore
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import javax.inject.Inject

class AuthInterceptor @Inject constructor(
    private val accountStore: AccountStore,
    private val rateLimitMonitor: RateLimitMonitor
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val urlString = original.url.toString()

        // Do not overwrite OAuth token exchange endpoints on github.com
        if (urlString.startsWith("https://github.com/login/")) {
            return chain.proceed(original)
        }

        val builder = original.newBuilder()
        if (original.header("Accept").isNullOrBlank()) {
            builder.header("Accept", "application/vnd.github+json")
        }
        builder.header("X-GitHub-Api-Version", "2022-11-28")

        if (original.header("Authorization").isNullOrBlank()) {
            val token = accountStore.getActiveTokenBlocking()
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
        }

        val customHost = accountStore.getActiveHostBlocking().trimEnd('/')
        if (customHost != "https://api.github.com" && urlString.startsWith("https://api.github.com")) {
            val parsedHost = customHost.toHttpUrlOrNull()
                ?: throw IOException("Invalid API host URL: $customHost")
            val isLocalhost = parsedHost.host == "localhost" || parsedHost.host == "127.0.0.1"
            if (parsedHost.scheme != "https" && !isLocalhost) {
                throw IOException("Insecure HTTP API host rejected. HTTPS is required.")
            }
            val updatedUrl = original.url.newBuilder()
                .scheme(parsedHost.scheme)
                .host(parsedHost.host)
                .port(parsedHost.port)
                .build()
            builder.url(updatedUrl)
        }

        var attempt = 0
        var response = chain.proceed(builder.build())
        rateLimitMonitor.updateFromHeaders(response.headers, response.code)

        // Exponential backoff for transient server errors or secondary rate limits
        while (attempt < 2 && (response.code == 429 || response.code == 502 || response.code == 503)) {
            val retryAfterSec = response.header("Retry-After")?.toLongOrNull()?.coerceIn(1L, 5L)
            val backoffMs = (retryAfterSec ?: (1L shl attempt)) * 1000L
            response.close()
            try {
                Thread.sleep(backoffMs)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            }
            attempt++
            response = chain.proceed(builder.build())
            rateLimitMonitor.updateFromHeaders(response.headers, response.code)
        }

        return response
    }
}
