package com.example.myapplication.data.sync

import com.example.myapplication.data.remote.dto.SyncRouteDeleteResultResponseDto
import com.example.myapplication.data.remote.dto.SyncRoutePushResultResponseDto

object BackendSyncErrorMessages {

    fun routePushConflicts(results: List<SyncRoutePushResultResponseDto>): String {
        val details = results
            .filterNot { result -> result.status == APPLIED_STATUS }
            .joinToString(separator = "; ") { result ->
                describeConflict(result.conflictCode, result.clientRouteId)
            }
        return "Не удалось синхронизировать маршруты: $details"
    }

    fun routeDeleteConflicts(results: List<SyncRouteDeleteResultResponseDto>): String {
        val details = results
            .filterNot { result -> result.status == APPLIED_STATUS }
            .joinToString(separator = "; ") { result ->
                describeConflict(result.conflictCode, result.clientRouteId)
            }
        return "Не удалось синхронизировать удаления: $details"
    }

    fun appliedWithoutRoute(clientRouteId: String): String {
        return "Backend подтвердил синхронизацию маршрута, но не вернул данные маршрута: $clientRouteId"
    }

    private fun describeConflict(code: String?, clientRouteId: String): String {
        val message = when (code) {
            "SERVER_ROUTE_NEWER" ->
                "на backend есть более новая версия маршрута"
            "DELETED_ON_SERVER" ->
                "маршрут уже удален на backend"
            "SERVER_ROUTE_MISSING" ->
                "маршрут не найден на backend"
            "CLIENT_ROUTE_ID_ALREADY_BOUND",
            "CLIENT_ROUTE_ID_BOUND_TO_OTHER_ROUTE" ->
                "локальный маршрут связан с другим маршрутом на backend"
            "MISSING_BASE_UPDATED_AT" ->
                "не хватает версии маршрута для безопасной синхронизации"
            null, "" ->
                "неизвестный конфликт"
            else ->
                "backend вернул конфликт $code"
        }
        return "$clientRouteId: $message"
    }

    private const val APPLIED_STATUS = "APPLIED"
}
