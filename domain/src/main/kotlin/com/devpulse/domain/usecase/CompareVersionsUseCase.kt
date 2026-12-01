package com.devpulse.domain.usecase

import javax.inject.Inject

class CompareVersionsUseCase @Inject constructor() {

    fun isNewer(latestTag: String, currentVersion: String): Boolean {
        val latest = parseParts(latestTag)
        val current = parseParts(currentVersion)
        val maxLen = maxOf(latest.size, current.size)
        for (i in 0 until maxLen) {
            val l = latest.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    private fun parseParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        return cleaned.split(".").map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }
}
