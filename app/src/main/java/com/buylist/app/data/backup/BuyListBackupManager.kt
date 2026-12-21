package com.buylist.app.data.backup

import com.buylist.app.model.BuyItem
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.PriceSnapshot
import com.buylist.app.model.RecurrenceMode
import com.buylist.app.ui.util.formatPrice
import org.json.JSONArray
import org.json.JSONObject

data class BuyListBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtMs: Long,
    val categories: List<Category>,
    val items: List<BuyItem>,
    val priceSnapshots: List<PriceSnapshot>,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object BuyListBackupManager {

    fun encodeToJson(payload: BuyListBackupPayload): String {
        val root = JSONObject()
        root.put("schemaVersion", payload.schemaVersion)
        root.put("exportedAtMs", payload.exportedAtMs)

        val categoriesArray = JSONArray()
        payload.categories.forEach { cat ->
            categoriesArray.put(
                JSONObject().apply {
                    put("id", cat.id)
                    put("name", cat.name)
                    put("iconName", cat.iconName)
                    put("colorHex", cat.colorHex)
                    put("sortOrder", cat.sortOrder)
                },
            )
        }
        root.put("categories", categoriesArray)

        val itemsArray = JSONArray()
        payload.items.forEach { item ->
            itemsArray.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("url", item.url)
                    put("storeName", item.storeName)
                    put("imageUrl", item.imageUrl ?: JSONObject.NULL)
                    put("priceCents", item.priceCents ?: JSONObject.NULL)
                    put("targetPriceCents", item.targetPriceCents ?: JSONObject.NULL)
                    put("currency", item.currency)
                    put("quantity", item.quantity)
                    put("kind", item.kind.name)
                    put("categoryId", item.categoryId ?: JSONObject.NULL)
                    put("priorityRank", item.priorityRank)
                    put("status", item.status.name)
                    put("recurrenceMode", item.recurrenceMode.name)
                    put("recurrenceIntervalDays", item.recurrenceIntervalDays ?: JSONObject.NULL)
                    put("lastBoughtAt", item.lastBoughtAt ?: JSONObject.NULL)
                    put("nextDueAt", item.nextDueAt ?: JSONObject.NULL)
                    put("notes", item.notes ?: JSONObject.NULL)
                    put("isOutOfStock", item.isOutOfStock)
                    put("lastCheckedAt", item.lastCheckedAt ?: JSONObject.NULL)
                    put("createdAt", item.createdAt)
                    put("updatedAt", item.updatedAt)
                },
            )
        }
        root.put("items", itemsArray)

        val snapshotsArray = JSONArray()
        payload.priceSnapshots.forEach { snap ->
            snapshotsArray.put(
                JSONObject().apply {
                    put("itemId", snap.itemId)
                    put("priceCents", snap.priceCents)
                    put("currency", snap.currency)
                    put("recordedAt", snap.recordedAt)
                },
            )
        }
        root.put("priceSnapshots", snapshotsArray)

        return root.toString(2)
    }

    fun decodeFromJson(rawJson: String): Result<BuyListBackupPayload> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Arquivo de backup vazio." }
        val root = JSONObject(trimmed)
        val version = root.optInt("schemaVersion", -1)
        require(version == BuyListBackupPayload.CURRENT_SCHEMA_VERSION) {
            "Versão de backup não suportada: $version"
        }

        val exportedAtMs = root.optLong("exportedAtMs", System.currentTimeMillis())

        val categories = mutableListOf<Category>()
        val catArr = root.optJSONArray("categories") ?: JSONArray()
        for (i in 0 until catArr.length()) {
            val obj = catArr.getJSONObject(i)
            val name = obj.optString("name", "").trim()
            if (name.isEmpty()) continue
            categories.add(
                Category(
                    id = obj.optLong("id", 0L),
                    name = name.take(60),
                    iconName = obj.optString("iconName", "tag").ifBlank { "tag" },
                    colorHex = obj.optString("colorHex", "#2E7D32").ifBlank { "#2E7D32" },
                    sortOrder = obj.optInt("sortOrder", i),
                ),
            )
        }

        val items = mutableListOf<BuyItem>()
        val itemArr = root.optJSONArray("items") ?: JSONArray()
        val now = System.currentTimeMillis()
        for (i in 0 until itemArr.length()) {
            val obj = itemArr.getJSONObject(i)
            val title = obj.optString("title", "").trim()
            if (title.isEmpty()) continue
            items.add(
                BuyItem(
                    id = obj.optLong("id", 0L),
                    title = title.take(240),
                    url = obj.optString("url", "").trim(),
                    storeName = obj.optString("storeName", "").trim(),
                    imageUrl = obj.optNullableString("imageUrl"),
                    priceCents = obj.optNullableLong("priceCents"),
                    targetPriceCents = obj.optNullableLong("targetPriceCents"),
                    currency = obj.optString("currency", "BRL").ifBlank { "BRL" },
                    quantity = obj.optInt("quantity", 1).coerceIn(1, 999),
                    kind = parseEnum(obj.optString("kind"), ItemKind.NEED),
                    categoryId = obj.optNullableLong("categoryId"),
                    priorityRank = obj.optInt("priorityRank", i),
                    status = parseEnum(obj.optString("status"), ItemStatus.ACTIVE),
                    recurrenceMode = parseEnum(obj.optString("recurrenceMode"), RecurrenceMode.NONE),
                    recurrenceIntervalDays = obj.optNullableInt("recurrenceIntervalDays"),
                    lastBoughtAt = obj.optNullableLong("lastBoughtAt"),
                    nextDueAt = obj.optNullableLong("nextDueAt"),
                    notes = obj.optNullableString("notes"),
                    isOutOfStock = obj.optBoolean("isOutOfStock", false),
                    lastCheckedAt = obj.optNullableLong("lastCheckedAt"),
                    createdAt = obj.optLong("createdAt", now),
                    updatedAt = obj.optLong("updatedAt", now),
                ),
            )
        }

        val snapshots = mutableListOf<PriceSnapshot>()
        val snapArr = root.optJSONArray("priceSnapshots") ?: JSONArray()
        for (i in 0 until snapArr.length()) {
            val obj = snapArr.getJSONObject(i)
            val price = obj.optLong("priceCents", -1L)
            if (price <= 0L) continue
            snapshots.add(
                PriceSnapshot(
                    itemId = obj.optLong("itemId", 0L),
                    priceCents = price,
                    currency = obj.optString("currency", "BRL").ifBlank { "BRL" },
                    recordedAt = obj.optLong("recordedAt", now),
                ),
            )
        }

        BuyListBackupPayload(
            schemaVersion = version,
            exportedAtMs = exportedAtMs,
            categories = categories,
            items = items,
            priceSnapshots = snapshots,
        )
    }

    fun formatQueueForShare(items: List<BuyItem>): String {
        if (items.isEmpty()) return "Minha Fila BuyList está vazia."
        val sb = StringBuilder()
        sb.appendLine("*Fila de Compras — BuyList*")
        sb.appendLine()
        var brlTotal = 0L
        items.forEachIndexed { idx, item ->
            val qty = item.quantity.coerceAtLeast(1)
            val lineTotal = item.priceCents?.let { it * qty }
            if (lineTotal != null && item.currency.equals("BRL", ignoreCase = true)) {
                brlTotal += lineTotal
            }
            val qtyLabel = if (qty > 1) " (×$qty)" else ""
            val priceLabel = if (lineTotal != null) " — ${formatPrice(lineTotal, item.currency)}" else ""
            val storeLabel = if (item.storeName.isNotBlank()) " [${item.storeName}]" else ""
            sb.appendLine("${idx + 1}. ${item.title}$qtyLabel$priceLabel$storeLabel")
            if (item.url.isNotBlank()) {
                sb.appendLine("   ${item.url}")
            }
        }
        if (brlTotal > 0L) {
            sb.appendLine()
            sb.append("Total estimado: *${formatPrice(brlTotal, "BRL")}*")
        }
        return sb.toString().trim()
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (isNull(key)) null else optString(key, "").takeIf { it.isNotBlank() }

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (isNull(key)) null else optLong(key)

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (isNull(key)) null else optInt(key)

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T =
        raw?.let { name -> enumValues<T>().firstOrNull { it.name.equals(name, ignoreCase = true) } }
            ?: fallback
}
