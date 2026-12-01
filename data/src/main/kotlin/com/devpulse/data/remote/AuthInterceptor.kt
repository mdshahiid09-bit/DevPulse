package com.devpulse.data.remote

import com.devpulse.data.local.AccountStore
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

class AuthInterceptor @Inject constructor(
    private val accountStore: AccountStore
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
            if (parsedHost != null) {
                val updatedUrl = original.url.newBuilder()
                    .scheme(parsedHost.scheme)
                    .host(parsedHost.host)
                    .port(parsedHost.port)
                    .build()
                builder.url(updatedUrl)
            }
        }

        return chain.proceed(builder.build())
    }
}
