package com.example.rick_and_morty_hub

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.rick_and_morty_hub.data.CharacterRepository
import com.example.rick_and_morty_hub.data.model.Character as DomainCharacter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.DateFormat
import java.util.Date

/** Управляет одной резервной копией, которая перемещается между Downloads и внутренней памятью. */
object BackupManager {
    private const val FILE_NAME = "RickAndMortyHub_characters.txt"
    private val RELATIVE_DIRECTORY = "${Environment.DIRECTORY_DOWNLOADS}/RickAndMortyHub/"
    private const val BACKUP_VERSION = 1

    data class OperationResult(
        val success: Boolean,
        val message: String,
        val characterCount: Int = 0
    )

    data class BackupInfo(
        val externalExists: Boolean,
        val internalExists: Boolean,
        val description: String
    )

    enum class BackupSource { DOWNLOADS, INTERNAL }

    /** Первичное создание — в Downloads. Если копия была убрана во внутреннюю память,
     * старая версия заменяется новой копией текущего кэша в Downloads. */
    suspend fun createExternalBackup(context: Context): OperationResult {
        AppLogger.start("BackupManager.createExternalBackup")
        return try {
            val snapshot = CharacterRepository(context).cachedSnapshot()
            if (snapshot.characters.isEmpty()) {
                return OperationResult(false, "Невозможно создать резервную копию: локальный список персонажей пуст.")
            }

            val content = serialize(snapshot.characters, snapshot.lastPage, snapshot.hasNext)
            writeExternalFile(context, content)
            verifyExternalFile(context, content)

            val internal = internalBackupFile(context)
            if (internal.exists() && !internal.delete()) {
                throw IOException("Новая копия создана в Downloads, но старый внутренний файл не удалось удалить.")
            }

            val result = OperationResult(
                true,
                "Резервная копия создана в Downloads/RickAndMortyHub. Персонажей: ${snapshot.characters.size}.",
                snapshot.characters.size
            )
            AppLogger.success("BackupManager.createExternalBackup", "characters=${snapshot.characters.size}, location=Downloads")
            result
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            AppLogger.error("BackupManager.createExternalBackup", error)
            OperationResult(false, "Ошибка создания резервной копии: ${error.localizedMessage ?: error.javaClass.simpleName}")
        }
    }

    /** Кнопка удаления не уничтожает файл: переносит его из Downloads во внутреннее хранилище. */
    fun moveBackupToInternal(context: Context): OperationResult {
        AppLogger.start("BackupManager.moveBackupToInternal", "move Downloads -> internal")
        return try {
            val info = getInfo(context)
            if (info.internalExists && !info.externalExists) {
                return OperationResult(true, "Резервная копия уже находится во внутреннем хранилище приложения.")
            }
            if (!info.externalExists) {
                return OperationResult(false, "Резервная копия не найдена.")
            }

            val content = readExternalFile(context)
                ?: throw IOException("Не удалось прочитать резервную копию из Downloads.")
            // Проверяем содержимое до перемещения, чтобы не сохранить повреждённый файл.
            deserialize(content)

            writeInternalFile(context, content)
            val internal = internalBackupFile(context)
            if (!internal.exists() || internal.length() == 0L || internal.readText(Charsets.UTF_8) != content) {
                throw IOException("Внутренняя копия не прошла проверку после записи.")
            }

            if (!deleteExternalFile(context)) {
                throw IOException("Копия сохранена во внутренней памяти, но исходный файл в Downloads не удалось удалить. Обе копии сохранены для безопасности.")
            }

            AppLogger.success("BackupManager.moveBackupToInternal", "moved Downloads -> internal")
            OperationResult(true, "Резервная копия перемещена из Downloads во внутреннее хранилище приложения.")
        } catch (error: Exception) {
            AppLogger.error("BackupManager.moveBackupToInternal", error)
            OperationResult(false, "Не удалось переместить резервную копию: ${error.localizedMessage ?: error.javaClass.simpleName}")
        }
    }

    /** Восстанавливает кэш. Если источник внутренний, после успешного восстановления
     * переносит сам файл резервной копии обратно в Downloads. */
    suspend fun restoreBackup(context: Context, source: BackupSource): OperationResult {
        AppLogger.start("BackupManager.restoreBackup", "source=$source")
        return try {
            val content = when (source) {
                BackupSource.INTERNAL -> {
                    val internal = internalBackupFile(context)
                    if (!internal.exists() || internal.length() == 0L) {
                        return OperationResult(false, "Внутренняя резервная копия не найдена.")
                    }
                    internal.readText(Charsets.UTF_8)
                }
                BackupSource.DOWNLOADS -> readExternalFile(context)
                    ?: return OperationResult(false, "Резервная копия в Downloads не найдена.")
            }

            val restored = deserialize(content)
            if (restored.characters.isEmpty()) {
                return OperationResult(false, "Резервная копия не содержит персонажей.")
            }

            CharacterRepository(context).replaceCache(restored.characters, restored.lastPage, restored.hasNext)

            if (source == BackupSource.INTERNAL) {
                // Сначала надёжно публикуем файл в Downloads, и только потом удаляем внутренний.
                writeExternalFile(context, content)
                verifyExternalFile(context, content)
                val internal = internalBackupFile(context)
                if (!internal.delete()) {
                    throw IOException("Данные восстановлены, копия создана в Downloads, но внутренний файл не удалось удалить.")
                }
            }

            val sourceText = if (source == BackupSource.DOWNLOADS) {
                "из Downloads"
            } else {
                "из внутренней памяти; файл резервной копии перенесён обратно в Downloads"
            }
            AppLogger.success("BackupManager.restoreBackup", "source=$source, characters=${restored.characters.size}")
            OperationResult(true, "Данные восстановлены $sourceText. Персонажей: ${restored.characters.size}.", restored.characters.size)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            AppLogger.error("BackupManager.restoreBackup", error)
            OperationResult(false, "Ошибка восстановления: ${error.localizedMessage ?: error.javaClass.simpleName}")
        }
    }

    fun getInfo(context: Context): BackupInfo {
        val internal = internalBackupFile(context)
        val external = runCatching { externalFileDetails(context) }.getOrNull()
        val internalExists = internal.exists() && internal.length() > 0L
        val externalExists = external != null
        val description = when {
            externalExists && internalExists -> "Обнаружены две копии. После успешной операции приложение объединит их в одну."
            externalExists -> "Резервная копия находится в Downloads/RickAndMortyHub. ${formatSize(external!!.first)}, изменена ${formatDate(external!!.second)}."
            internalExists -> "Резервная копия находится во внутреннем хранилище приложения. ${formatSize(internal.length())}."
            else -> "Резервная копия отсутствует."
        }
        return BackupInfo(externalExists, internalExists, description)
    }

    private data class RestoredData(val characters: List<DomainCharacter>, val lastPage: Int, val hasNext: Boolean)

    private fun serialize(characters: List<DomainCharacter>, lastPage: Int, hasNext: Boolean): String =
        JSONObject().apply {
            put("format", "RickAndMortyHub character export")
            put("version", BACKUP_VERSION)
            put("created_at", System.currentTimeMillis())
            put("last_page", lastPage)
            put("has_next", hasNext)
            put("characters", JSONArray().apply {
                characters.forEach { character ->
                    put(JSONObject().apply {
                        put("id", character.id)
                        put("name", character.name)
                        put("status", character.status)
                        put("species", character.species)
                        put("gender", character.gender)
                        put("origin", character.origin)
                    })
                }
            })
        }.toString(2)

    private fun deserialize(content: String): RestoredData {
        val root = JSONObject(content)
        require(root.optInt("version", -1) == BACKUP_VERSION) { "Неподдерживаемая версия файла." }
        val array = root.optJSONArray("characters") ?: throw IOException("В файле отсутствует список персонажей.")
        val characters = ArrayList<DomainCharacter>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: throw IOException("Некорректная запись персонажа №${index + 1}.")
            require(item.has("id") && item.has("name")) { "У персонажа отсутствуют обязательные поля." }
            characters += DomainCharacter(
                id = item.getInt("id"),
                name = item.getString("name"),
                status = item.optString("status"),
                species = item.optString("species"),
                gender = item.optString("gender"),
                origin = item.optString("origin")
            )
        }
        return RestoredData(characters.distinctBy { it.id }, root.optInt("last_page", 0), root.optBoolean("has_next", true))
    }

    private fun internalBackupFile(context: Context): File {
        val directory = File(context.filesDir, "backup")
        if (!directory.exists() && !directory.mkdirs()) throw IOException("Не удалось создать внутреннюю папку резервных копий.")
        return File(directory, FILE_NAME)
    }

    private fun writeInternalFile(context: Context, content: String) {
        val destination = internalBackupFile(context)
        val temporary = File(destination.parentFile, "${destination.name}.tmp")
        temporary.writeText(content, Charsets.UTF_8)
        if (!temporary.renameTo(destination)) {
            temporary.copyTo(destination, overwrite = true)
            if (!temporary.delete()) temporary.deleteOnExit()
        }
    }

    private fun writeExternalFile(context: Context, content: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val existingUri = findMediaStoreUri(context)
            if (existingUri != null) {
                resolver.openOutputStream(existingUri, "wt")?.use { output ->
                    output.write(content.toByteArray(Charsets.UTF_8))
                    output.flush()
                } ?: throw IOException("Не удалось открыть файл резервной копии для записи в Downloads.")
            } else {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, FILE_NAME)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_DIRECTORY)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val uri = resolver.insert(collection, values)
                    ?: throw IOException("Не удалось создать файл в Downloads/RickAndMortyHub.")
                try {
                    resolver.openOutputStream(uri, "w")?.use { output ->
                        output.write(content.toByteArray(Charsets.UTF_8))
                        output.flush()
                    } ?: throw IOException("Не удалось открыть созданный файл для записи в Downloads.")
                    val publish = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    if (resolver.update(uri, publish, null, null) <= 0) {
                        throw IOException("Файл записан, но не удалось завершить его сохранение в Downloads.")
                    }
                } catch (error: Exception) {
                    resolver.delete(uri, null, null)
                    throw error
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val directory = File(downloads, "RickAndMortyHub")
            if (!directory.exists() && !directory.mkdirs()) throw IOException("Не удалось создать папку Downloads/RickAndMortyHub.")
            File(directory, FILE_NAME).writeText(content, Charsets.UTF_8)
        }
        verifyExternalFile(context, content)
    }

    private fun verifyExternalFile(context: Context, expectedContent: String) {
        val actual = readExternalFile(context)
            ?: throw IOException("Файл записан, но не обнаружен в Downloads.")
        if (actual != expectedContent) throw IOException("Проверка содержимого файла в Downloads не пройдена.")
    }

    private fun readExternalFile(context: Context): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val uri = findMediaStoreUri(context) ?: return null
            return context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }
        val file = legacyExternalFile()
        return if (file.exists()) file.readText(Charsets.UTF_8) else null
    }

    private fun deleteExternalFile(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val uri = findMediaStoreUri(context) ?: return false
            return context.contentResolver.delete(uri, null, null) > 0
        }
        val file = legacyExternalFile()
        return file.exists() && file.delete()
    }

    private fun externalFileDetails(context: Context): Pair<Long, Long>? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val uri = findMediaStoreUri(context) ?: return null
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DATE_MODIFIED),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) return cursor.getLong(0) to (cursor.getLong(1) * 1000L)
            }
            return null
        }
        val file = legacyExternalFile()
        return if (file.exists()) file.length() to file.lastModified() else null
    }

    private fun findMediaStoreUri(context: Context): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.RELATIVE_PATH)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=?"
        val downloadsPath = Environment.DIRECTORY_DOWNLOADS.trim('/').lowercase()
        val expectedPath = "$downloadsPath/rickandmortyhub"
        var fallback: Uri? = null
        context.contentResolver.query(
            collection, projection, selection, arrayOf(FILE_NAME),
            "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val pathIndex = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            while (cursor.moveToNext()) {
                val path = if (pathIndex >= 0) cursor.getString(pathIndex).orEmpty().trim('/').lowercase() else ""
                val uri = ContentUris.withAppendedId(collection, cursor.getLong(idIndex))
                if (path == expectedPath) return uri
                if (path == downloadsPath || path.startsWith("$downloadsPath/")) {
                    if (fallback == null) fallback = uri
                }
            }
        }
        return fallback
    }

    @Suppress("DEPRECATION")
    private fun legacyExternalFile(): File = File(
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "RickAndMortyHub"),
        FILE_NAME
    )

    private fun formatSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes Б"
        bytes < 1024 * 1024 -> "%.1f КБ".format(bytes / 1024f)
        else -> "%.1f МБ".format(bytes / (1024f * 1024f))
    }

    private fun formatDate(time: Long): String = DateFormat.getDateTimeInstance().format(Date(time))
}
