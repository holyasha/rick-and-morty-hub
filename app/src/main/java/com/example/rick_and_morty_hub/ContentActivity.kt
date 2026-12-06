package com.example.rick_and_morty_hub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.rick_and_morty_hub.data.CharacterRepository
import com.example.rick_and_morty_hub.data.model.Character
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ContentScreen(onSettingsClick: () -> Unit) {
    val context = LocalContext.current
    val settingsLabel = androidx.compose.ui.res.stringResource(R.string.settings)
    val repository = remember(context) { CharacterRepository(context) }
    val userPreferences by UserPreferencesStore.preferences(context).collectAsState(
        initial = UserPreferences()
    )
    val characters by repository.observeCharacters().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(false) }
    var hasNext by remember { mutableStateOf(true) }
    var nextPage by remember { mutableStateOf(1) }
    var retryPage by remember { mutableStateOf(1) }
    var error by remember { mutableStateOf<String?>(null) }
    var isOfflineCache by remember { mutableStateOf(false) }

    suspend fun loadPage(page: Int) {
        if (isLoading) return

        AppLogger.start("ContentScreen.loadPage", "page=$page")
        isLoading = true
        retryPage = page
        error = null

        try {
            // Сначала проверяем сеть, чтобы не запускать заведомо бесполезный API-запрос.
            // Проверка выполняется для обновления, первой загрузки и пагинации.
            val connectionIssue = NetworkStatusChecker.connectionIssue(context)
            if (connectionIssue != null) {
                if (page == 1) {
                    isOfflineCache = characters.isNotEmpty()
                    nextPage = runCatching { repository.cachedLastPage() + 1 }.getOrDefault(1)
                    hasNext = runCatching { repository.cachedHasNext() }.getOrDefault(true)
                }
                error = connectionIssue
                AppLogger.start("ContentScreen.networkPrecheck", connectionIssue)
                return
            }

            val result = repository.loadPage(page)
            hasNext = result.hasNext
            nextPage = repository.cachedLastPage() + 1
            isOfflineCache = false

            if (result.characters.isEmpty() && page == 1) {
                error = "Сервер не вернул персонажей"
            }

            AppLogger.success(
                "ContentScreen.loadPage",
                "page=$page, visible=${characters.size}, hasNext=${result.hasNext}"
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            AppLogger.error("ContentScreen.loadPage(page=$page)", exception)
            if (page == 1) {
                // Room продолжает отдавать сохранённый список через Flow.
                isOfflineCache = characters.isNotEmpty()
                nextPage = runCatching { repository.cachedLastPage() + 1 }.getOrDefault(1)
                hasNext = runCatching { repository.cachedHasNext() }.getOrDefault(true)
            }
            error = NetworkStatusChecker.userMessage(exception)
        } finally {
            isLoading = false
        }
    }

    // Холодный старт: сначала читаем Room. API вызывается автоматически только
    // в том случае, если таблица персонажей пуста.
    LaunchedEffect(Unit) {
        AppLogger.screen("ContentScreen", "entered")
        val cached = repository.cachedCharacters()
        if (cached.isEmpty()) {
            loadPage(1)
        } else {
            nextPage = repository.cachedLastPage() + 1
            hasNext = repository.cachedHasNext()
            AppLogger.success("ContentScreen.coldStart", "loaded ${cached.size} characters from Room")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.characters_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { scope.launch { loadPage(1) } },
                    enabled = !isLoading
                ) {
                    Text(androidx.compose.ui.res.stringResource(R.string.refresh))
                }
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier
                        .size(44.dp)
                        .semantics {
                            contentDescription = settingsLabel
                        }
                ) {
                    Text("⚙", fontSize = 22.sp, maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (isOfflineCache && characters.isNotEmpty()) {
            Text(
                "Нет подключения. Показаны данные из базы Room.",
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(Modifier.height(8.dp))
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { scope.launch { loadPage(retryPage) } },
                enabled = !isLoading
            ) {
                Text("Повторить подключение")
            }
        }

        if (isLoading && characters.isEmpty()) {
            CircularProgressIndicator()
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(characters, key = { it.id }) { character ->
                CharacterCard(
                    character,
                    showOrigin = userPreferences.showCharacterOrigin
                )
                Spacer(Modifier.height(8.dp))
            }

            if (hasNext && characters.isNotEmpty()) {
                item {
                    Button(
                        onClick = { scope.launch { loadPage(nextPage) } },
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator()
                        } else {
                            Text("Загрузить ещё")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CharacterCard(character: Character, showOrigin: Boolean = true) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                character.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(androidx.compose.ui.res.stringResource(R.string.character_status, character.status))
            Text(androidx.compose.ui.res.stringResource(R.string.character_species, character.species))
            Text(androidx.compose.ui.res.stringResource(R.string.character_gender, character.gender))
            if (showOrigin) {
                Text(androidx.compose.ui.res.stringResource(R.string.character_origin, character.origin))
            }
        }
    }
}
