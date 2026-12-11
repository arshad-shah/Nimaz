package com.arshadshah.nimaz.data.local.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "asma_ul_husna")
data class AsmaUlHusnaEntity(
    @PrimaryKey val id: Int,
    val number: Int,
    @ColumnInfo(name = "name_arabic") val nameArabic: String,
    @ColumnInfo(name = "name_transliteration") val nameTransliteration: String,
    @ColumnInfo(name = "name_english") val nameEnglish: String,
    val meaning: String,
    val explanation: String,
    val benefits: String,
    @ColumnInfo(name = "quran_references") val quranReferences: String, // JSON array stored as string
    @ColumnInfo(name = "usage_in_dua") val usageInDua: String,
    @ColumnInfo(name = "display_order") val displayOrder: Int
)
