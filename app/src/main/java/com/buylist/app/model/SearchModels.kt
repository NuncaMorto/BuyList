package com.buylist.app.model

import androidx.compose.runtime.Immutable
import java.util.Locale
import kotlin.math.roundToInt

enum class SearchSegment {
    ALL,
    FASHION_SPORTS,
    TECH_HOME,
    HEALTH_GROCERY,
}

enum class SearchSortMode {
    RELEVANCE,
    PRICE_ASC,
    PRICE_DESC,
}

@Immutable
data class ProductVariantOption(
    val group: String,
    val label: String,
    val available: Boolean,
    val priceCents: Long? = null,
    val skuUrl: String? = null,
)

@Immutable
data class ProductSpec(
    val key: String,
    val value: String,
)

@Immutable
data class SearchProductHit(
    val id: String,
    val title: String,
    val url: String,
    val storeName: String,
    val storeKey: String,
    val brand: String? = null,
    val imageUrl: String? = null,
    val priceCents: Long? = null,
    val listPriceCents: Long? = null,
    val currency: String = "BRL",
    val installmentsText: String? = null,
    val rating: Float? = null,
    val reviewCount: Int? = null,
    val availableSizes: List<String> = emptyList(),
    val materialSummary: String? = null,
    val variants: List<ProductVariantOption> = emptyList(),
    val specs: List<ProductSpec> = emptyList(),
    val categoryHint: String? = null,
    val needsDetailFetch: Boolean = false,
) {
    val discountPercent: Int?
        get() {
            val list = listPriceCents ?: return null
            val current = priceCents ?: return null
            if (list <= 0L || current <= 0L || list <= current) return null
            val pct = (((list - current).toDouble() / list.toDouble()) * 100.0).roundToInt()
            return pct.takeIf { it in 1..99 }
        }

    fun mergedWith(details: ProductDetails): SearchProductHit = copy(
        brand = brand?.takeIf { it.isNotBlank() } ?: details.brand?.takeIf { it.isNotBlank() },
        materialSummary = materialSummary?.takeIf { it.isNotBlank() }
            ?: details.materialSummary?.takeIf { it.isNotBlank() },
        availableSizes = mergeUniqueStrings(availableSizes, details.availableSizes),
        variants = mergeVariants(variants, details.variants),
        specs = mergeSpecs(specs, details.specs),
        needsDetailFetch = false,
    )
}

@Immutable
data class StoreSearchStatus(
    val storeName: String,
    val storeKey: String,
    val hitCount: Int,
    val ok: Boolean,
    val errorHint: String? = null,
)

@Immutable
data class MultiStoreSearchResult(
    val query: String,
    val hits: List<SearchProductHit>,
    val storeStatuses: List<StoreSearchStatus>,
)

@Immutable
data class ProductDetails(
    val url: String,
    val brand: String? = null,
    val materialSummary: String? = null,
    val availableSizes: List<String> = emptyList(),
    val variants: List<ProductVariantOption> = emptyList(),
    val specs: List<ProductSpec> = emptyList(),
    val descriptionSnippet: String? = null,
)

fun formatSearchItemNotes(
    selectedVariants: Map<String, String>,
    material: String?,
    specs: List<ProductSpec>,
    maxSpecs: Int = 6,
): String? {
    val lines = mutableListOf<String>()

    val variantParts = selectedVariants.entries
        .mapNotNull { (group, label) ->
            val g = group.trim()
            val l = label.trim()
            if (g.isEmpty() || l.isEmpty()) null else "$g: $l"
        }
    if (variantParts.isNotEmpty()) {
        lines.add(variantParts.joinToString(" • "))
    }

    val selectedKeysNormalized = selectedVariants.keys
        .map { it.trim().lowercase(Locale.ROOT) }
        .toHashSet()

    val cleanMaterial = material?.trim()?.takeIf { it.isNotEmpty() }
    if (cleanMaterial != null) {
        val prefixed = if (
            cleanMaterial.startsWith("material:", ignoreCase = true) ||
            cleanMaterial.startsWith("composição:", ignoreCase = true) ||
            cleanMaterial.startsWith("composicao:", ignoreCase = true)
        ) {
            cleanMaterial
        } else {
            "Material: $cleanMaterial"
        }
        lines.add(prefixed)
    }

    if (maxSpecs > 0 && specs.isNotEmpty()) {
        val seenKeys = mutableSetOf<String>()
        val specParts = mutableListOf<String>()
        for (spec in specs) {
            if (specParts.size >= maxSpecs) break
            val key = spec.key.trim()
            val value = spec.value.trim()
            if (key.isEmpty() || value.isEmpty()) continue
            val normalizedKey = key.lowercase(Locale.ROOT)
            if (normalizedKey in selectedKeysNormalized) continue
            if (cleanMaterial != null && normalizedKey in MATERIAL_SPEC_KEYS) continue
            if (!seenKeys.add(normalizedKey)) continue
            specParts.add("$key: $value")
        }
        if (specParts.isNotEmpty()) {
            lines.add(specParts.joinToString(" | "))
        }
    }

    return lines.joinToString("\n").takeIf { it.isNotBlank() }
}

private val MATERIAL_SPEC_KEYS = setOf("material", "composição", "composicao")

private fun mergeUniqueStrings(primary: List<String>, secondary: List<String>): List<String> {
    if (secondary.isEmpty()) return primary
    if (primary.isEmpty()) return secondary.filter { it.isNotBlank() }.distinctBy { it.trim().lowercase(Locale.ROOT) }
    val seen = mutableSetOf<String>()
    val result = mutableListOf<String>()
    for (item in primary + secondary) {
        val trimmed = item.trim()
        if (trimmed.isEmpty()) continue
        if (seen.add(trimmed.lowercase(Locale.ROOT))) {
            result.add(trimmed)
        }
    }
    return result
}

private fun mergeVariants(
    primary: List<ProductVariantOption>,
    secondary: List<ProductVariantOption>,
): List<ProductVariantOption> {
    if (secondary.isEmpty()) return primary
    if (primary.isEmpty()) return secondary
    val seen = mutableSetOf<Pair<String, String>>()
    val result = mutableListOf<ProductVariantOption>()
    for (variant in primary + secondary) {
        val key = variant.group.trim().lowercase(Locale.ROOT) to variant.label.trim().lowercase(Locale.ROOT)
        if (seen.add(key)) {
            result.add(variant)
        }
    }
    return result
}

private fun mergeSpecs(
    primary: List<ProductSpec>,
    secondary: List<ProductSpec>,
): List<ProductSpec> {
    if (secondary.isEmpty()) return primary
    if (primary.isEmpty()) return secondary
    val seen = mutableSetOf<String>()
    val result = mutableListOf<ProductSpec>()
    for (spec in primary + secondary) {
        val key = spec.key.trim().lowercase(Locale.ROOT)
        if (key.isEmpty() || spec.value.isBlank()) continue
        if (seen.add(key)) {
            result.add(spec)
        }
    }
    return result
}
