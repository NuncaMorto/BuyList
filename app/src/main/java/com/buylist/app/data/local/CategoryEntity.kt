package com.buylist.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val sortOrder: Int = 0,
)

object DefaultCategories {
    val all: List<CategoryEntity> = listOf(
        CategoryEntity(name = "Mercado", iconName = "shopping_cart", colorHex = "#2E7D32", sortOrder = 0),
        CategoryEntity(name = "Casa", iconName = "home", colorHex = "#00897B", sortOrder = 1),
        CategoryEntity(name = "Tech", iconName = "devices", colorHex = "#1565C0", sortOrder = 2),
        CategoryEntity(name = "Moda", iconName = "checkroom", colorHex = "#8E24AA", sortOrder = 3),
        CategoryEntity(name = "Saúde & Farmácia", iconName = "medical_services", colorHex = "#C62828", sortOrder = 4),
        CategoryEntity(name = "Esporte", iconName = "fitness_center", colorHex = "#EF6C00", sortOrder = 5),
        CategoryEntity(name = "Lazer", iconName = "sports_esports", colorHex = "#5E35B1", sortOrder = 6),
    )
}
