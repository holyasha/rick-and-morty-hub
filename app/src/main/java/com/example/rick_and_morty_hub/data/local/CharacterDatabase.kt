package com.example.rick_and_morty_hub.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Локальная SQLite-база данных, доступ к которой организован через Room.
 */
@Database(
    entities = [CharacterEntity::class, CacheMetadata::class],
    version = 1,
    exportSchema = false
)
abstract class CharacterDatabase : RoomDatabase() {

    abstract fun characterDao(): CharacterDao

    companion object {
        private const val DATABASE_NAME = "rick_and_morty_hub.db"

        @Volatile
        private var INSTANCE: CharacterDatabase? = null

        fun getInstance(context: Context): CharacterDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CharacterDatabase::class.java,
                    DATABASE_NAME
                )
                    // Однократный перенос ранее сохранённого SharedPreferences-кэша
                    // в новую базу Room при её первом создании.
                    .addCallback(object : RoomDatabase.Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            migrateLegacyCache(context.applicationContext, db)
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }

        private fun migrateLegacyCache(context: Context, db: SupportSQLiteDatabase) {
            val preferences = context.getSharedPreferences(
                "rick_and_morty_cache",
                Context.MODE_PRIVATE
            )
            val json = preferences.getString("characters_json", null) ?: return
            val type = object : TypeToken<List<CharacterEntity>>() {}.type

            val characters = runCatching {
                Gson().fromJson<List<CharacterEntity>>(json, type).orEmpty()
            }.getOrDefault(emptyList())

            characters.forEach { character ->
                val values = ContentValues().apply {
                    put("id", character.id)
                    put("name", character.name)
                    put("status", character.status)
                    put("species", character.species)
                    put("gender", character.gender)
                    put("origin", character.origin)
                }
                db.insert("characters", SQLiteDatabase.CONFLICT_REPLACE, values)
            }

            val lastPage = preferences.getInt("last_loaded_page", 0)
            val metadata = ContentValues().apply {
                put("id", 1)
                put("last_page", lastPage)
                put("has_next", 1)
            }
            db.insert("cache_metadata", SQLiteDatabase.CONFLICT_REPLACE, metadata)

            // После переноса старый JSON-кэш больше не нужен: рабочее хранилище — Room.
            preferences.edit().clear().apply()
        }
    }
}
