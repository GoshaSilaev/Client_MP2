package com.example.myapplication.core.util

import retrofit2.HttpException
import java.io.IOException

fun Throwable.toUserMessage(
    defaultMessage: String,
    badRequestMessage: String = "Проверь введенные данные."
): String {
    return when (this) {
        is HttpException -> when (code()) {
            400 -> badRequestMessage
            401, 403 -> "Сессия истекла. Войди снова."
            404 -> "Данные не найдены."
            in 500..599 -> "Сервер приложения временно недоступен."
            else -> defaultMessage
        }

        is IOException -> "Нет соединения. Проверь интернет и сервер приложения."
        is IllegalArgumentException -> message.orUserMessage(defaultMessage)
        is IllegalStateException -> message.orUserMessage(defaultMessage)
        else -> message.orUserMessage(defaultMessage)
    }
}

private fun String?.orUserMessage(defaultMessage: String): String {
    val text = this?.trim().orEmpty()
    if (text.isBlank()) return defaultMessage
    val cleaned = text
        .replace("backend", "сервер", ignoreCase = true)
        .replace("Backend", "Сервер")
    return if (cleaned.any { char -> char in '\u0400'..'\u04FF' }) {
        cleaned
    } else {
        defaultMessage
    }
}
