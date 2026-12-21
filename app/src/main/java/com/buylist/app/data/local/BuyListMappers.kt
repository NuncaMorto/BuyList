package com.buylist.app.data.local

import com.buylist.app.model.BuyItem
import com.buylist.app.model.Category
import com.buylist.app.model.PriceSnapshot

fun CategoryEntity.toModel(): Category =
    Category(
        id = id,
        name = name,
        iconName = iconName,
        colorHex = colorHex,
        sortOrder = sortOrder,
    )

fun Category.toEntity(): CategoryEntity =
    CategoryEntity(
        id = id,
        name = name,
        iconName = iconName,
        colorHex = colorHex,
        sortOrder = sortOrder,
    )

fun BuyItemEntity.toModel(): BuyItem =
    BuyItem(
        id = id,
        title = title,
        url = url,
        storeName = storeName,
        imageUrl = imageUrl,
        priceCents = priceCents,
        targetPriceCents = targetPriceCents,
        currency = currency,
        quantity = quantity.coerceAtLeast(1),
        kind = kind,
        categoryId = categoryId,
        priorityRank = priorityRank,
        status = status,
        recurrenceMode = recurrenceMode,
        recurrenceIntervalDays = recurrenceIntervalDays,
        lastBoughtAt = lastBoughtAt,
        nextDueAt = nextDueAt,
        notes = notes,
        isOutOfStock = isOutOfStock,
        lastCheckedAt = lastCheckedAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

fun BuyItem.toEntity(): BuyItemEntity =
    BuyItemEntity(
        id = id,
        title = title,
        url = url,
        storeName = storeName,
        imageUrl = imageUrl,
        priceCents = priceCents,
        targetPriceCents = targetPriceCents,
        currency = currency,
        quantity = quantity.coerceAtLeast(1),
        kind = kind,
        categoryId = categoryId,
        priorityRank = priorityRank,
        status = status,
        recurrenceMode = recurrenceMode,
        recurrenceIntervalDays = recurrenceIntervalDays,
        lastBoughtAt = lastBoughtAt,
        nextDueAt = nextDueAt,
        notes = notes,
        isOutOfStock = isOutOfStock,
        lastCheckedAt = lastCheckedAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

fun PriceSnapshotEntity.toModel(): PriceSnapshot =
    PriceSnapshot(
        id = id,
        itemId = itemId,
        priceCents = priceCents,
        currency = currency,
        recordedAt = recordedAt,
    )

fun PriceSnapshot.toEntity(): PriceSnapshotEntity =
    PriceSnapshotEntity(
        id = id,
        itemId = itemId,
        priceCents = priceCents,
        currency = currency,
        recordedAt = recordedAt,
    )
