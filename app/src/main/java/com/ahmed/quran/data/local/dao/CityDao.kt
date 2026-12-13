package com.ahmed.quran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ahmed.quran.data.local.entity.CityEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CityDao {

    @Query("SELECT * FROM cities ORDER BY country ASC, nameAr ASC")
    fun observeAll(): Flow<List<CityEntity>>

    @Query("SELECT * FROM cities ORDER BY country ASC, nameAr ASC")
    suspend fun getAll(): List<CityEntity>

    @Query("SELECT * FROM cities WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CityEntity?

    @Query("SELECT COUNT(*) FROM cities")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cities: List<CityEntity>)
}
