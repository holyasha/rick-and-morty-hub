Исправление согласованности исходников лабораторной 5

1. Распакуйте содержимое архива поверх проекта с заменой файлов.
2. ОБЯЗАТЕЛЬНО удалите старый файл:
   app/src/main/java/com/example/rick_and_morty_hub/data/CharacterData.kt

   В нём повторно объявлены CharacterRepository и PageResult из старой реализации
   лабораторной 3. В актуальной версии они находятся в data/CharacterRepository.kt.
   ZIP не может безопасно удалить файл из вашей папки проекта, поэтому это действие
   нужно выполнить вручную.

3. Убедитесь, что в проекте присутствуют:
   - data/local/CharacterCache.kt
   - data/local/CharacterDao.kt
   - data/local/CharacterDatabase.kt
   - data/model/Character.kt
   - AppLogger.kt
   - AuthViewModel.kt

4. Не удаляйте data/model/Character.kt.
5. Синхронизируйте Gradle, затем выполните Build > Clean Project и Build > Make Project.

Причина ошибок ContentActivity:
Большинство ошибок observeCharacters, cachedHasNext, size и id являются каскадными:
старый CharacterData.kt повторно объявляет CharacterRepository/PageResult и ломает
разрешение типов. После удаления старого файла и замены согласованного набора исходников
ContentActivity использует Room Flow и актуальный CharacterRepository.

В BackupManager.kt используется явный alias DomainCharacter, а восстановление передаёт
в replaceCache список персонажей, lastPage и hasNext.
