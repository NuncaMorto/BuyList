package com.buylist.app.ui.util

import com.buylist.app.model.ItemKind
import com.buylist.app.model.RecurrenceMode
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

private val PtBrLocale: Locale = Locale.forLanguageTag("pt-BR")
private val DateFormatterPtBr: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", PtBrLocale)
private const val DAY_MS = 86_400_000L

/**
 * Allocation-light integer currency formatting (avoids creating DecimalFormat/DecimalFormatSymbols per recomposition).
 */
fun formatPrice(priceCents: Long?, currency: String = "BRL"): String {
    if (priceCents == null) return "Sem preço"

    val negative = priceCents < 0L
    val absCents = abs(priceCents)
    val integerPart = absCents / 100L
    val centsPart = absCents % 100L

    val prefix = when (currency.trim().uppercase(Locale.ROOT)) {
        "", "BRL" -> "R$"
        "USD" -> "US$"
        "EUR" -> "€"
        else -> currency.trim().uppercase(Locale.ROOT)
    }

    val intStr = integerPart.toString()
    val sb = StringBuilder(prefix.length + intStr.length + 8)
    if (negative) sb.append('-')
    sb.append(prefix).append(' ')

    val len = intStr.length
    for (i in 0 until len) {
        sb.append(intStr[i])
        val remaining = len - i - 1
        if (remaining > 0 && remaining % 3 == 0) {
            sb.append('.')
        }
    }
    sb.append(',')
    if (centsPart < 10L) sb.append('0')
    sb.append(centsPart)
    return sb.toString()
}

/**
 * Parses user-friendly currency inputs into cents:
 * - "129,90" -> 12990
 * - "1.299,90" -> 129990
 * - "129.90" -> 12990
 * - "1,299.90" -> 129990
 * - "129" -> 12900
 * - "R$ 49,90" -> 4990
 * Returns null when blank or invalid.
 */
fun parsePriceInputToCents(rawInput: String): Long? {
    val cleaned = rawInput
        .trim()
        .replace("R$", "", ignoreCase = true)
        .replace("US$", "", ignoreCase = true)
        .replace("€", "")
        .replace("\\s+".toRegex(), "")
    if (cleaned.isEmpty()) return null

    if (cleaned.any { !it.isDigit() && it != ',' && it != '.' }) {
        return null
    }

    val lastComma = cleaned.lastIndexOf(',')
    val lastDot = cleaned.lastIndexOf('.')

    val normalized = when {
        lastComma >= 0 && lastDot >= 0 -> {
            if (lastComma > lastDot) {
                cleaned.replace(".", "").replace(",", ".")
            } else {
                cleaned.replace(",", "")
            }
        }
        lastComma >= 0 -> {
            val digitsAfter = cleaned.length - lastComma - 1
            val commaCount = cleaned.count { it == ',' }
            if (commaCount == 1 && digitsAfter in 1..2) {
                cleaned.replace(",", ".")
            } else if (digitsAfter == 3 && cleaned.substring(0, lastComma).isNotEmpty()) {
                cleaned.replace(",", "")
            } else {
                cleaned.replace(",", ".")
            }
        }
        lastDot >= 0 -> {
            val digitsAfter = cleaned.length - lastDot - 1
            val dotCount = cleaned.count { it == '.' }
            if (dotCount == 1 && digitsAfter in 1..2) {
                cleaned
            } else if (digitsAfter == 3 && cleaned.substring(0, lastDot).isNotEmpty()) {
                cleaned.replace(".", "")
            } else {
                cleaned
            }
        }
        else -> cleaned
    }

    val decimal = normalized.toBigDecimalOrNull() ?: return null
    if (decimal < BigDecimal.ZERO) return null
    return decimal
        .movePointRight(2)
        .setScale(0, RoundingMode.HALF_UP)
        .longValueExact()
}

fun formatPriceInputFromCents(priceCents: Long?): String {
    if (priceCents == null) return ""
    val negative = priceCents < 0L
    val absCents = abs(priceCents)
    val integerPart = absCents / 100L
    val centsPart = absCents % 100L
    val sb = StringBuilder(16)
    if (negative) sb.append('-')
    sb.append(integerPart).append(',')
    if (centsPart < 10L) sb.append('0')
    sb.append(centsPart)
    return sb.toString()
}

fun formatDatePtBr(epochMs: Long?): String? {
    if (epochMs == null) return null
    return Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .format(DateFormatterPtBr)
}

fun formatRemainingCyclePtBr(
    mode: RecurrenceMode,
    intervalDays: Int?,
    nextDueAt: Long?,
    nowEpochMs: Long = System.currentTimeMillis(),
): String {
    if (mode == RecurrenceMode.ON_DEPLETION) {
        return "Sob demanda"
    }
    if (mode == RecurrenceMode.INTERVAL_DAYS) {
        if (nextDueAt != null) {
            val diffMs = nextDueAt - nowEpochMs
            return when {
                diffMs <= 0L -> "Reposição prevista para hoje"
                else -> {
                    val days = ceil(diffMs / DAY_MS.toDouble()).toInt().coerceAtLeast(1)
                    if (days == 1) "Próxima reposição em 1 dia"
                    else "Próxima reposição em $days dias"
                }
            }
        }
        if (intervalDays != null && intervalDays > 0) {
            return "A cada $intervalDays dias"
        }
    }
    return "Sob demanda"
}

/**
 * Returns elapsed fraction in `0f..1f` for `INTERVAL_DAYS` items, or `null` for non-interval items
 * or when there is not enough timestamp data.
 */
fun computeRecurrenceProgress(
    mode: RecurrenceMode,
    intervalDays: Int?,
    lastBoughtAt: Long?,
    nextDueAt: Long?,
    nowEpochMs: Long = System.currentTimeMillis(),
): Float? {
    if (mode != RecurrenceMode.INTERVAL_DAYS) return null

    val startMs: Long
    val endMs: Long
    when {
        lastBoughtAt != null && nextDueAt != null && nextDueAt > lastBoughtAt -> {
            startMs = lastBoughtAt
            endMs = nextDueAt
        }
        lastBoughtAt != null && intervalDays != null && intervalDays > 0 -> {
            startMs = lastBoughtAt
            endMs = lastBoughtAt + intervalDays * DAY_MS
        }
        nextDueAt != null && intervalDays != null && intervalDays > 0 -> {
            endMs = nextDueAt
            startMs = nextDueAt - intervalDays * DAY_MS
        }
        else -> return null
    }

    val totalSpan = (endMs - startMs).toDouble()
    if (totalSpan <= 0.0) return 1f
    val elapsed = (nowEpochMs - startMs).toDouble()
    return (elapsed / totalSpan).toFloat().coerceIn(0f, 1f)
}

fun formatRecurrenceBadge(mode: RecurrenceMode, intervalDays: Int?): String? = when (mode) {
    RecurrenceMode.NONE -> null
    RecurrenceMode.ON_DEPLETION -> "Quando acabar"
    RecurrenceMode.INTERVAL_DAYS -> {
        val days = intervalDays ?: 30
        "A cada $days dias"
    }
}

fun ItemKind.labelPtBr(): String = when (this) {
    ItemKind.RECURRING -> "Recorrente"
    ItemKind.NEED -> "Necessidade"
    ItemKind.WANT -> "Supérfluo"
}

fun ItemKind.pluralLabelPtBr(): String = when (this) {
    ItemKind.RECURRING -> "Recorrentes"
    ItemKind.NEED -> "Necessidades"
    ItemKind.WANT -> "Supérfluos"
}
