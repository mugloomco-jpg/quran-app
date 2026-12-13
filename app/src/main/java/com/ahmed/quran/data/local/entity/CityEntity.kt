package com.ahmed.quran.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cities")
data class CityEntity(
    @PrimaryKey val id: Long,
    val nameAr: String,
    val nameEn: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    val method: String
)
