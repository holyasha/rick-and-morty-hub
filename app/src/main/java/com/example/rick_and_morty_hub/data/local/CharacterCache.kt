package com.example.rick_and_morty_hub.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Строка таблицы персонажей Room.
 * Поля соответствуют доменной модели Character.
 */
@Entity(tableName = "characters")
data class CharacterEntity(
    @PrimaryKey
    val id: Int,
    val name: String,
    val status: String,
    val species: String,
    val gender: String,
    val origin: String
)

/**
 * Метаданные кэша: последняя загруженная страница и наличие следующей страницы API.
 */
@Entity(tableName = "cache_metadata")
data class CacheMetadata(
    @PrimaryKey
    val id: Int = 1,
    @ColumnInfo(name = "last_page")
    val lastPage: Int = 0,
    @ColumnInfo(name = "has_next")
    val hasNext: Boolean = true
)
