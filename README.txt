ИСПРАВЛЕНИЕ BackupManager.kt ДЛЯ ЛАБОРАТОРНОЙ 5

В архиве только один файл: app/src/main/java/com/example/rick_and_morty_hub/BackupManager.kt

Что исправлено:
- Тип персонажа указан через явный alias DomainCharacter, чтобы Kotlin не подменял его java.lang.Character.
- Методы создания и восстановления резервной копии являются suspend и совместимы с Room-версией CharacterRepository.
- cachedSnapshot() вызывается из suspend-контекста.
- replaceCache() вызывается с тремя параметрами: персонажи, последняя страница и hasNext.

Важно: этот файл рассчитан на лабораторную 5, где CharacterRepository находится в data/CharacterRepository.kt и использует Room, а модель находится в data/model/Character.kt.
Не смешивайте его со старым data/CharacterData.kt. Если такой файл существует, удалите его, поскольку он повторно объявляет CharacterRepository/PageResult.

Применение: распакуйте архив в корень проекта с заменой BackupManager.kt, затем Sync Gradle и Make Project.
