ИСПРАВЛЕНИЕ СБОРКИ LAB 5 — Rick and Morty Hub

В архиве собран согласованный набор изменённых и необходимых исходных файлов для лабораторной 5.
Файлы нужно распаковать в корень проекта rick_and_morty_hub с заменой существующих.

ВАЖНО: после копирования вручную удалите старый файл, если он существует:
app/src/main/java/com/example/rick_and_morty_hub/data/CharacterData.kt

Он содержит старые объявления CharacterRepository и PageResult и конфликтует с новой реализацией в data/CharacterRepository.kt.
Не удаляйте data/model/Character.kt — это актуальная модель персонажа.

Что исправлено относительно ошибок из лога:
- единая версия CharacterRepository и PageResult;
- Room DAO и база согласованы с репозиторием;
- Character импортируется из data.model.Character, а не java.lang.Character;
- AppLogger.kt и AuthViewModel.kt включены в патч;
- экраны входа, регистрации и настроек приведены к сигнатурам, вызываемым MainActivity;
- MainActivity исправлен: restoreAction явно имеет тип () -> Unit, чтобы не передавать Function0<Job> вместо Function0<Unit>;
- KSP оставлен версии 2.3.11 для AGP 9 built-in Kotlin.

После копирования:
1. Удалите старый CharacterData.kt по указанному пути, если он есть.
2. В Android Studio выполните File > Sync Project with Gradle Files.
3. Выполните Build > Clean Project, затем Build > Make Project.
4. Если появятся новые ошибки, пришлите полный свежий Build Output.

Архив содержит только исходники и конфигурацию, нужные для исправления; полный проект и build-каталоги не включены.
