package com.xiaohongshu.app.core.util

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object Formatters {

    private val ISO: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")
    private val SPACE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val DATE_ONLY: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val MONTH_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd")
    private val HOUR_MINUTE: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val YEAR_MONTH_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun parseApiTime(raw: String): Long {
        if (raw.isBlank()) return 0L
        val text = raw.trim()
        val parsed: LocalDateTime? = runCatching { LocalDateTime.parse(text, ISO) }
            .recoverCatching { LocalDateTime.parse(text, SPACE) }
            .recoverCatching {

                LocalDate.parse(text, DATE_ONLY).atStartOfDay()
            }
            .getOrNull()
        return parsed?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: 0L
    }

    private fun toLocal(epochMillis: Long): LocalDateTime =
        LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault())

    fun formatNoteTime(epochMillis: Long): String {
        if (epochMillis <= 0) return ""
        val time = toLocal(epochMillis)
        val today = LocalDate.now()
        return when (time.toLocalDate()) {
            today -> "今天 ${time.format(HOUR_MINUTE)}"
            today.minusDays(1) -> "昨天 ${time.format(HOUR_MINUTE)}"
            else -> time.format(MONTH_DAY)
        }
    }

    fun formatRelative(epochMillis: Long): String {
        if (epochMillis <= 0) return ""
        val now = System.currentTimeMillis()
        val diffMinutes = ChronoUnit.MINUTES.between(
            toLocal(epochMillis), toLocal(now),
        )
        return when {
            diffMinutes < 1 -> "刚刚"
            diffMinutes < 60 -> "${diffMinutes}分钟前"
            diffMinutes < 60 * 24 -> "${diffMinutes / 60}小时前"
            diffMinutes < 60 * 24 * 2 -> "昨天 ${toLocal(epochMillis).format(HOUR_MINUTE)}"
            diffMinutes < 60 * 24 * 30 -> toLocal(epochMillis).format(MONTH_DAY)
            else -> toLocal(epochMillis).format(YEAR_MONTH_DAY)
        }
    }

    fun formatConversationTime(epochMillis: Long): String {
        if (epochMillis <= 0) return ""
        val time = toLocal(epochMillis)
        val today = LocalDate.now()
        return when (time.toLocalDate()) {
            today -> time.format(HOUR_MINUTE)
            today.minusDays(1) -> "昨天"
            today.minusYears(1) -> time.format(MONTH_DAY)
            else -> time.format(YEAR_MONTH_DAY)
        }
    }

    fun formatCount(count: Int): String {
        if (count <= 0) return ""
        if (count < 10_000) return count.toString()
        val wan = count / 10_000.0

        val text = if (wan >= 100) "%.0f".format(wan) else "%.1f".format(wan)
        return text.trimEnd('0').trimEnd('.') + "万"
    }

    fun formatBadge(count: Long): String = if (count > 99) "99+" else count.toString()

    fun formatStatCount(count: Long): String =
        if (count <= 0) "0" else formatCount(count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())

    fun redIdOf(redId: String, userId: Long): String =
        redId.ifBlank { userId.toString() }
}
