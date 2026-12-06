package com.example.rick_and_morty_hub

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.rick_and_morty_hub.ui.theme.RickAndMortyTheme

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val language = AppSettings.getLanguage(newBase)
        super.attachBaseContext(LocaleHelper.applyLanguage(newBase, language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d("Lifecycle", "MainActivity: onCreate")
        // Уведомления хранятся только в DataStore; удаляем оставшиеся ключи старых версий.
        AppSettings.removeLegacyNotificationPreference(this)

        setContent {
            RickAndMortyTheme(
                darkTheme = AppSettings.isDarkTheme(this),
                fontScale = AppSettings.getFontScale(this)
            ) {
                MainNavigation()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Log.d("Lifecycle", "MainActivity: onStart")
    }

    override fun onResume() {
        super.onResume()
        Log.d("Lifecycle", "MainActivity: onResume")
    }

    override fun onPause() {
        Log.d("Lifecycle", "MainActivity: onPause")
        super.onPause()
    }

    override fun onStop() {
        Log.d("Lifecycle", "MainActivity: onStop")
        super.onStop()
    }

    override fun onDestroy() {
        Log.d("Lifecycle", "MainActivity: onDestroy")
        super.onDestroy()
    }
}

@Composable
fun MainNavigation() {
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = "login"
    ) {
        composable("login") {
            LifecycleLogger("LoginScreen")
            StartScreenWrapper(navController, authViewModel)
        }
        composable("registration") {
            LifecycleLogger("RegistrationScreen")
            RegistrationScreenWrapper(navController, authViewModel)
        }
        composable("content") {
            LifecycleLogger("ContentScreen")
            ContentScreenWrapper(navController)
        }
        composable("settings") {
            LifecycleLogger("SettingsScreen")
            SettingsScreenWrapper(navController)
        }
    }
}

@Composable
fun LifecycleLogger(screenName: String) {
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> AppLogger.screen(screenName, "ON_CREATE")
                Lifecycle.Event.ON_START -> AppLogger.screen(screenName, "ON_START")
                Lifecycle.Event.ON_RESUME -> AppLogger.screen(screenName, "ON_RESUME")
                Lifecycle.Event.ON_PAUSE -> AppLogger.screen(screenName, "ON_PAUSE")
                Lifecycle.Event.ON_STOP -> AppLogger.screen(screenName, "ON_STOP")
                Lifecycle.Event.ON_DESTROY -> AppLogger.screen(screenName, "ON_DESTROY")
                else -> {}
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}

@Composable
fun StartScreenWrapper(
    navController: NavHostController,
    authViewModel: AuthViewModel
) {
    StartScreen(
        registeredLogin = authViewModel.registeredLogin,
        loginError = authViewModel.loginError,
        onCredentialsChanged = authViewModel::clearLoginError,
        onRegistrationClick = {
            AppLogger.start("Navigation.openRegistration")
            navController.navigate("registration")
        },
        onLoginClick = { login, password ->
            AppLogger.start("Auth.loginAttempt")
            if (authViewModel.authenticate(login, password)) {
                AppLogger.success("Auth.loginAttempt")
                navController.navigate("content") {
                    popUpTo("login") { inclusive = true }
                    launchSingleTop = true
                }
            } else {
                AppLogger.success("Auth.loginAttempt", "rejected")
            }
        }
    )
}

@Composable
fun RegistrationScreenWrapper(
    navController: NavHostController,
    authViewModel: AuthViewModel
) {
    RegistrationScreen(
        onRegister = { user ->
            AppLogger.start("Auth.register")
            authViewModel.register(user)
            AppLogger.success("Auth.register")
            navController.popBackStack("login", inclusive = false)
        },
        onBackToLogin = {
            AppLogger.start("Navigation.registrationBackToLogin")
            navController.popBackStack("login", inclusive = false)
        }
    )
}

@Composable
fun ContentScreenWrapper(navController: NavHostController) {
    ContentScreen(onSettingsClick = {
        AppLogger.start("Navigation.openSettings")
        navController.navigate("settings")
    })
}

@Composable
fun SettingsScreenWrapper(navController: NavHostController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val userPreferences by UserPreferencesStore.preferences(context).collectAsState(
        initial = UserPreferences()
    )

    val darkTheme = AppSettings.isDarkTheme(context)
    val fontScale = AppSettings.getFontScale(context)
    val language = AppSettings.getLanguage(context)
    val backupState = remember { mutableStateOf(BackupManager.getInfo(context)) }
    var pendingStorageAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.WRITE_EXTERNAL_STORAGE] == true
        val action = pendingStorageAction
        pendingStorageAction = null
        if (granted) {
            action?.invoke()
        } else {
            android.app.AlertDialog.Builder(context)
                .setTitle("Нет разрешения")
                .setMessage("Для работы с общей папкой Downloads на Android 9 и ниже необходимо разрешение на чтение и запись файлов.")
                .setPositiveButton(R.string.ok, null)
                .show()
        }
    }

    fun withStoragePermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingStorageAction = action
            storagePermissionLauncher.launch(arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ))
        } else {
            action()
        }
    }

    fun refreshBackupState() {
        backupState.value = BackupManager.getInfo(context)
    }

    fun showBackupResult(title: String, result: BackupManager.OperationResult) {
        android.app.AlertDialog.Builder(context)
            .setTitle(title)
            .setMessage(result.message)
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    SettingsScreen(
        initialDarkTheme = darkTheme,
        initialFontScale = fontScale,
        initialLanguage = language,
        initialNotifications = userPreferences.notificationsEnabled,
        initialShowOrigin = userPreferences.showCharacterOrigin,
        initialExternalBackupExists = backupState.value.externalExists,
        initialInternalBackupExists = backupState.value.internalExists,
        backupInfo = backupState.value.description,
        onDarkThemeChanged = { enabled ->
            AppLogger.start("Settings.changeDarkTheme", "enabled=$enabled")
            AppSettings.setDarkTheme(context, enabled)
            (context as? ComponentActivity)?.recreate()
        },
        onFontScaleChanged = { scale ->
            AppLogger.start("Settings.changeFontScale", "scale=$scale")
            AppSettings.setFontScale(context, scale)
            (context as? ComponentActivity)?.recreate()
        },
        onLanguageChanged = { selectedLanguage ->
            AppLogger.start("Settings.changeLanguage", "language=$selectedLanguage")
            if (selectedLanguage != AppSettings.getLanguage(context)) {
                AppSettings.setLanguage(context, selectedLanguage)
                (context as? ComponentActivity)?.recreate()
            }
        },
        onNotificationsChanged = { enabled ->
            AppLogger.start("Settings.changeNotifications", "enabled=$enabled")
            scope.launch { UserPreferencesStore.setNotificationsEnabled(context, enabled) }
        },
        onShowOriginChanged = { enabled ->
            AppLogger.start("Settings.changeShowOrigin", "enabled=$enabled")
            scope.launch { UserPreferencesStore.setShowCharacterOrigin(context, enabled) }
        },
        onCreateExternalBackup = {
            withStoragePermission {
                scope.launch {
                    AppLogger.start("Settings.createBackupButton")
                    try {
                        val result = withContext(Dispatchers.IO) {
                            BackupManager.createExternalBackup(context)
                        }
                        refreshBackupState()
                        showBackupResult(
                            if (result.success) "Резервная копия создана" else "Ошибка создания резервной копии",
                            result
                        )
                    } catch (error: Exception) {
                        AppLogger.error("Settings.createBackupButton", error)
                        showBackupResult(
                            "Ошибка создания резервной копии",
                            BackupManager.OperationResult(false, error.localizedMessage ?: "Неизвестная ошибка")
                        )
                    }
                }
            }
        },
        onRestoreBackup = {
            val info = BackupManager.getInfo(context)
            // В штатном режиме копия только одна. Если остались файлы от старой версии,
            // внутренний источник выбирается первым, чтобы затем вернуть копию в Downloads.
            val source = when {
                info.internalExists -> BackupManager.BackupSource.INTERNAL
                info.externalExists -> BackupManager.BackupSource.DOWNLOADS
                else -> null
            }
            if (source == null) {
                showBackupResult(
                    "Резервная копия отсутствует",
                    BackupManager.OperationResult(false, "Сначала создайте резервную копию.")
                )
            } else {
                val sourceLabel = if (source == BackupManager.BackupSource.DOWNLOADS) {
                    "из папки Downloads"
                } else {
                    "из внутренней памяти приложения. После восстановления файл будет возвращён в Downloads"
                }
                android.app.AlertDialog.Builder(context)
                    .setTitle(R.string.restore_backup)
                    .setMessage("Восстановить данные $sourceLabel?")
                    .setPositiveButton(R.string.restore) { _, _ ->
                        val restoreAction: () -> Unit = {
                            scope.launch {
                                AppLogger.start("Settings.restoreBackupButton", "source=$source")
                                try {
                                    val result = withContext(Dispatchers.IO) {
                                        BackupManager.restoreBackup(context, source)
                                    }
                                    refreshBackupState()
                                    showBackupResult(
                                        if (result.success) "Восстановление завершено" else "Ошибка восстановления",
                                        result
                                    )
                                    if (result.success) {
                                        navController.navigate("content") {
                                            popUpTo("content") { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                } catch (error: Exception) {
                                    AppLogger.error("Settings.restoreBackupButton", error)
                                    showBackupResult(
                                        "Ошибка восстановления",
                                        BackupManager.OperationResult(false, error.localizedMessage ?: "Неизвестная ошибка")
                                    )
                                }
                            }
                        }
                        if (source == BackupManager.BackupSource.DOWNLOADS) {
                            withStoragePermission(restoreAction)
                        } else {
                            restoreAction()
                        }
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        },
        onMoveBackupToInternal = {
            android.app.AlertDialog.Builder(context)
                .setTitle(R.string.move_backup_to_internal)
                .setMessage(R.string.move_backup_to_internal_question)
                .setPositiveButton(R.string.move) { _, _ ->
                    val currentInfo = BackupManager.getInfo(context)
                    val moveAction = {
                        AppLogger.start("Settings.moveBackupToInternalButton")
                        val result = BackupManager.moveBackupToInternal(context)
                        refreshBackupState()
                        showBackupResult(
                            if (result.success) "Резервная копия перемещена" else "Ошибка перемещения",
                            result
                        )
                    }
                    if (currentInfo.externalExists) {
                        withStoragePermission(moveAction)
                    } else {
                        moveAction()
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        },
        onClearCache = {
            AppLogger.start("Settings.clearCacheButton")
            android.app.AlertDialog.Builder(context)
                .setTitle(R.string.clear_local_cache)
                .setMessage(R.string.clear_local_cache_question)
                .setPositiveButton(R.string.delete) { _, _ ->
                    scope.launch {
                        try {
                            com.example.rick_and_morty_hub.data.CharacterRepository(context).clearCache()
                            android.app.AlertDialog.Builder(context)
                                .setTitle(R.string.ok)
                                .setMessage(R.string.local_cache_cleared)
                                .setPositiveButton(R.string.ok, null)
                                .show()
                            navController.navigate("content") {
                                popUpTo("content") { inclusive = true }
                                launchSingleTop = true
                            }
                        } catch (error: Exception) {
                            AppLogger.error("Settings.clearCacheButton", error)
                            showBackupResult(
                                "Ошибка очистки кэша",
                                BackupManager.OperationResult(false, error.localizedMessage ?: "Неизвестная ошибка")
                            )
                        }
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    )
}
