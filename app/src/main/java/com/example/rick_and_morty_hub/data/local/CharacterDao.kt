package com.example.rick_and_morty_hub.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * DAO содержит операции чтения и изменения таблиц Room.
 * observeAll() возвращает Flow, поэтому интерфейс автоматически получает изменения БД.
 */
@Dao
interface CharacterDao {

    @Query("SELECT * FROM characters ORDER BY id ASC")
    fun observeAll(): Flow<List<CharacterEntity>>

    @Query("SELECT * FROM characters ORDER BY id ASC")
    suspend fun getAll(): List<CharacterEntity>

    @Query("SELECT COUNT(*) FROM characters")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(characters: List<CharacterEntity>)

    @Update
    suspend fun update(character: CharacterEntity)

    @Delete
    suspend fun delete(character: CharacterEntity)

    @Query("DELETE FROM characters")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMetadata(metadata: CacheMetadata)

    @Query("SELECT last_page FROM cache_metadata WHERE id = 1")
    suspend fun getLastPage(): Int?

    @Query("SELECT has_next FROM cache_metadata WHERE id = 1")
    suspend fun getHasNext(): Boolean?

    @Query("DELETE FROM cache_metadata")
    suspend fun deleteMetadata()
}
