package com.fintrack.app.core.data.local.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recurring_transactions")
data class RecurringTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: String,
    val type: String, // Store Enum as String
    val amount: Double,
    val category: String,
    val startDate: Long,
    val frequency: String, // Store Enum as String
    val notes: String?,
    /** Date of the last occurrence already added as a transaction (null = not tracked yet). */
    val lastGeneratedDate: Long? = null
)