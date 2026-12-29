package com.hearth.core.database

import androidx.room.TypeConverter

/**
 * Room type converters. Member id lists are stored as comma-separated
 * strings — safe because ids are UUIDs (never contain commas).
 */
class Converters {

    @TypeConverter
    fun fromStringList(value: List<String>): String = value.joinToString(",")

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isBlank()) emptyList() else value.split(",")
}
