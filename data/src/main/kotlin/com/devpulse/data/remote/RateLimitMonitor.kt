package com.devpulse.data.remote

import com.devpulse.domain.model.RateLimitInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Headers
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RateLimitMonitor @Inject constructor() {
    private val _rateLimit = MutableStateFlow(RateLimitInfo())
    val rateLimit: StateFlow<RateLimitInfo> = _rateLimit.asStateFlow()

    fun updateFromHeaders(headers: Headers, statusCode: Int) {
        val limit = headers["X-RateLimit-Limit"]?.toIntOrNull()
        val remaining = headers["X-RateLimit-Remaining"]?.toIntOrNull()
        val reset = headers["X-RateLimit-Reset"]?.toLongOrNull()
        if (limit != null || remaining != null || reset != null) {
            val rem = remaining ?: _rateLimit.value.remaining
            _rateLimit.value = RateLimitInfo(
                limit = limit ?: _rateLimit.value.limit,
                remaining = rem,
                resetEpochSeconds = reset ?: _rateLimit.value.resetEpochSeconds,
                isRateLimited = (statusCode == 403 || statusCode == 429) && rem == 0
            )
        } else if (statusCode == 429) {
            _rateLimit.value = _rateLimit.value.copy(isRateLimited = true)
        }
    }
}
