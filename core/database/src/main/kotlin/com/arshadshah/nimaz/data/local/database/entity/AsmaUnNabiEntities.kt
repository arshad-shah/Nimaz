package com.arshadshah.nimaz.data.local.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "asma_un_nabi")
data class AsmaUnNabiEntity(
    @PrimaryKey val id: Int,
    val number: Int,
    @ColumnInfo(name = "name_arabic") val nameArabic: String,
    @ColumnInfo(name = "name_transliteration") val nameTransliteration: String,
    @ColumnInfo(name = "name_english") val nameEnglish: String,
    val meaning: String,
    val explanation: String,
    val source: String,
    @ColumnInfo(name = "display_order") val displayOrder: Int
)
