package com.arshadshah.nimaz.data.local.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "zakat_history")
data class ZakatHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val calculatedAt: Long,
    val totalAssets: Double,
    val totalLiabilities: Double,
    val netWorth: Double,
    val zakatDue: Double,
    val nisabType: String,
    val nisabValue: Double,
    val isPaid: Boolean = false,
    val paidAt: Long? = null,
    val notes: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    /**
     * The ISO 4217 code the calculation was made in. Added in user-database v2 (C3): `""` on
     * every row saved before, which the history reads in the current zakat currency.
     */
    @ColumnInfo(defaultValue = "")
    val currency: String = "",
)
