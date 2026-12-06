package com.buylist.app.data.local

import com.buylist.app.model.BuyItem
import com.buylist.app.model.Category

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
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
