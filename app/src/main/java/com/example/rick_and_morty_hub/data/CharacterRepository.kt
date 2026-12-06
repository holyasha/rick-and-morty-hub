package com.example.rick_and_morty_hub.data

import android.content.Context
import androidx.room.withTransaction
import com.example.rick_and_morty_hub.AppLogger
import com.example.rick_and_morty_hub.data.local.CacheMetadata
import com.example.rick_and_morty_hub.data.local.CharacterDatabase
import com.example.rick_and_morty_hub.data.local.CharacterEntity
import com.example.rick_and_morty_hub.data.model.Character
import com.example.rick_and_morty_hub.data.model.CharacterCacheSnapshot
import com.example.rick_and_morty_hub.data.remote.ApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Репозиторий объединяет Room и сетевой API.
 * Экран получает данные из Room через Flow, а сеть используется для обновления БД.
 */
class CharacterRepository(context: Context) {

    private val database = CharacterDatabase.getInstance(context.applicationContext)
    private val dao = database.characterDao()

    /** Наблюдаемый список. Любое изменение таблицы Room приводит к новому значению Flow. */
    fun observeCharacters(): Flow<List<Character>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    suspend fun cachedCharacters(): List<Character> =
        dao.getAll().map { it.toDomain() }

    suspend fun cachedLastPage(): Int = dao.getLastPage() ?: 0

    suspend fun cachedHasNext(): Boolean = dao.getHasNext() ?: true

    suspend fun cachedSnapshot(): CharacterCacheSnapshot =
        CharacterCacheSnapshot(
            characters = cachedCharacters(),
            lastPage = cachedLastPage(),
            hasNext = cachedHasNext()
        )

    suspend fun replaceCache(
        characters: List<Character>,
        lastPage: Int,
        hasNext: Boolean = true
    ) {
        AppLogger.start(
            "CharacterRepository.replaceCache",
            "characters=${characters.size}, lastPage=$lastPage"
        )
        database.withTransaction {
            dao.deleteAll()
            dao.insertAll(characters.distinctBy { it.id }.map { it.toEntity() })
            dao.saveMetadata(
                CacheMetadata(
                    lastPage = lastPage.coerceAtLeast(0),
                    hasNext = hasNext
                )
            )
        }
        AppLogger.success("CharacterRepository.replaceCache", "characters=${characters.size}")
    }

    suspend fun clearCache() {
        AppLogger.start("CharacterRepository.clearCache")
        database.withTransaction {
            dao.deleteAll()
            dao.deleteMetadata()
        }
        AppLogger.success("CharacterRepository.clearCache")
    }

    /** Загружает страницу API и сохраняет её в Room в одной транзакции. */
    suspend fun loadPage(page: Int): PageResult {
        require(page > 0) { "Номер страницы должен быть положительным" }

        AppLogger.start("CharacterRepository.loadPage", "page=$page")
        val response = try {
            withContext(Dispatchers.IO) {
                ApiClient.api.getCharacters(page)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            AppLogger.error("RickAndMortyApi.getCharacters(page=$page)", error)
            throw IOException(
                "Не удалось получить страницу $page из Rick and Morty API: " +
                    (error.localizedMessage ?: error.javaClass.simpleName),
                error
            )
        }

        val entities = response.results.orEmpty().map { dto ->
            CharacterEntity(
                id = dto.id,
                name = dto.name.orEmpty(),
                status = dto.status.orEmpty(),
                species = dto.species.orEmpty(),
                gender = dto.gender.orEmpty(),
                origin = dto.origin?.name.orEmpty()
            )
        }
        val hasNext = !response.info?.next.isNullOrBlank()

        database.withTransaction {
            dao.insertAll(entities)
            val previousLastPage = dao.getLastPage() ?: 0
            dao.saveMetadata(
                CacheMetadata(
                    lastPage = maxOf(page, previousLastPage),
                    hasNext = hasNext
                )
            )
        }

        AppLogger.success(
            "CharacterRepository.loadPage",
            "page=$page, received=${entities.size}, hasNext=$hasNext"
        )

        return PageResult(
            characters = entities.map { it.toDomain() },
            hasNext = hasNext
        )
    }
}

data class PageResult(
    val characters: List<Character>,
    val hasNext: Boolean
)

private fun CharacterEntity.toDomain() = Character(
    id = id,
    name = name,
    status = status,
    species = species,
    gender = gender,
    origin = origin
)

private fun Character.toEntity() = CharacterEntity(
    id = id,
    name = name,
    status = status,
    species = species,
    gender = gender,
    origin = origin
)
