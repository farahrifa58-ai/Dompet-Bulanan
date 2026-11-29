package com.example.data.local

import androidx.room.TypeConverter
import com.example.domain.TransactionType

class Converters {
    @TypeConverter
    fun fromTransactionType(type: TransactionType): String = type.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType {
        return runCatching { TransactionType.valueOf(value) }.getOrDefault(TransactionType.EXPENSE)
    }
}
