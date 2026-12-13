package com.ahmed.quran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ahmed.quran.data.local.entity.LastReadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LastReadDao {

    @Query("SELECT * FROM last_read WHERE id = 1 LIMIT 1")
    fun observe(): Flow<LastReadEntity?>

    @Query("SELECT * FROM last_read WHERE id = 1 LIMIT 1")
    suspend fun get(): LastReadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entity: LastReadEntity)
}
