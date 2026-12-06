package com.example.rick_and_morty_hub

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import retrofit2.HttpException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Предварительная проверка сети перед запросом к Rick and Morty API.
 * Проверка VALIDATED показывает, что Android подтвердил доступ в интернет,
 * но не гарантирует доступность конкретного API.
 */
object NetworkStatusChecker {

    fun connectionIssue(context: Context): String? {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE)
                as? ConnectivityManager
            ?: return "Не удалось проверить подключение к интернету. Повторите попытку."

        val network = manager.activeNetwork
            ?: return "Нет подключения к сети. Включите Wi-Fi или мобильный интернет."

        val capabilities = manager.getNetworkCapabilities(network)
            ?: return "Не удалось определить состояние сети. Проверьте подключение и повторите попытку."

        val hasInternetCapability =
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternetCapability) {
            return "Сеть подключена, но доступ в интернет отсутствует. Проверьте Wi-Fi или мобильную сеть."
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        ) {
            return "Android не подтвердил доступ в интернет. Проверьте подключение, авторизацию в Wi-Fi или попробуйте мобильную сеть."
        }

        return null
    }

    /**
     * Преобразует техническую причину сбоя в понятную пользователю подсказку.
     * При этом не утверждает, что VPN обязателен: он может помочь, если доступ
     * к API ограничен сетью или регионом.
     */
    fun userMessage(error: Throwable): String {
        val cause = generateSequence(error) { it.cause }.toList()

        return when {
            cause.any { it is UnknownHostException } ->
                "Не удалось найти сервер Rick and Morty API. Проверьте интернет и DNS. " +
                    "Если доступ к API ограничен вашей сетью или регионом, попробуйте включить VPN."

            cause.any { it is SocketTimeoutException } ->
                "Сервер долго не отвечает. Проверьте интернет и повторите попытку. " +
                    "Если соединение блокируется сетью, попробуйте VPN."

            cause.any { it is ConnectException } ->
                "Не удалось установить соединение с сервером. Проверьте интернет; " +
                    "если доступ к API ограничен провайдером или регионом, попробуйте VPN."

            cause.any { it is SSLException } ->
                "Не удалось установить защищённое соединение с сервером. Проверьте дату и время устройства, " +
                    "настройки сети и при необходимости попробуйте VPN."

            cause.filterIsInstance<HttpException>().firstOrNull() != null -> {
                val code = cause.filterIsInstance<HttpException>().first().code()
                when (code) {
                    401, 403 -> "Сервер отклонил запрос (HTTP $code). Проверьте доступ к API и настройки сети; при региональном ограничении попробуйте VPN."
                    404 -> "Запрашиваемые данные не найдены на сервере (HTTP 404)."
                    in 500..599 -> "На стороне Rick and Morty API произошла ошибка (HTTP $code). Попробуйте позже."
                    else -> "Сервер вернул ошибку HTTP $code. Повторите попытку позже."
                }
            }

            else ->
                "Не удалось загрузить данные. Проверьте подключение к интернету и повторите попытку. " +
                    "Если API недоступен в вашей сети, попробуйте включить VPN."
        }
    }
}
