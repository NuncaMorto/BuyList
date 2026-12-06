package com.buylist.app.ui.theme

import com.buylist.app.model.ItemKind
import com.buylist.app.model.RecurrenceMode
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

private val PtBrLocale = Locale("pt", "BR")

fun formatPrice(priceCents: Long?, currency: String = "BRL"): String {
    if (priceCents == null) return "Sem preço"

    val symbols = DecimalFormatSymbols(PtBrLocale).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    val formatter = DecimalFormat("#,##0.00", symbols)
    val amount = BigDecimal.valueOf(abs(priceCents), 2)
    val formattedNumber = formatter.format(amount)
    val sign = if (priceCents < 0) "-" else ""

    val prefix = when (currency.uppercase(Locale.ROOT)) {
        "BRL" -> "R$"
        "USD" -> "US$"
        "EUR" -> "€"
        else -> currency.uppercase(Locale.ROOT)
    }
    return "$sign$prefix $formattedNumber"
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
                // Brazilian format: 1.299,90
                cleaned.replace(".", "").replace(",", ".")
            } else {
                // US format: 1,299.90
                cleaned.replace(",", "")
            }
        }
        lastComma >= 0 -> {
            val digitsAfter = cleaned.length - lastComma - 1
            val commaCount = cleaned.count { it == ',' }
            if (commaCount == 1 && digitsAfter in 1..2) {
                cleaned.replace(",", ".")
            } else if (digitsAfter == 3 && cleaned.substring(0, lastComma).isNotEmpty()) {
                // e.g. "1,299"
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
                // Brazilian thousands separator without decimals: "1.299"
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
    val symbols = DecimalFormatSymbols(PtBrLocale).apply {
        decimalSeparator = ','
    }
    val formatter = DecimalFormat("0.00", symbols).apply {
        isGroupingUsed = false
    }
    return formatter.format(BigDecimal.valueOf(priceCents, 2))
}

fun formatDatePtBr(epochMs: Long?): String? {
    if (epochMs == null) return null
    val formatter = SimpleDateFormat("dd/MM/yyyy", PtBrLocale)
    return formatter.format(Date(epochMs))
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
            val dayMs = 86_400_000.0
            return when {
                diffMs <= 0L -> "Reposição prevista para hoje"
                else -> {
                    val days = ceil(diffMs / dayMs).toInt().coerceAtLeast(1)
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
