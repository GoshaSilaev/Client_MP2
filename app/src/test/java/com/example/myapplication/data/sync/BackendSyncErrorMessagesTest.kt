package com.example.myapplication.data.sync

import com.example.myapplication.data.remote.dto.SyncRouteDeleteResultResponseDto
import com.example.myapplication.data.remote.dto.SyncRoutePushResultResponseDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendSyncErrorMessagesTest {

    @Test
    fun `push conflicts map backend codes to user readable text`() {
        val message = BackendSyncErrorMessages.routePushConflicts(
            listOf(
                SyncRoutePushResultResponseDto(
                    clientRouteId = "route-local-1",
                    status = "CONFLICT",
                    conflictCode = "SERVER_ROUTE_NEWER"
                ),
                SyncRoutePushResultResponseDto(
                    clientRouteId = "route-local-2",
                    status = "CONFLICT",
                    conflictCode = "CLIENT_ROUTE_ID_BOUND_TO_OTHER_ROUTE"
                )
            )
        )

        assertTrue(message.contains("route-local-1: на backend есть более новая версия маршрута"))
        assertTrue(message.contains("route-local-2: локальный маршрут связан с другим маршрутом на backend"))
    }

    @Test
    fun `delete conflicts map missing route and unknown code`() {
        val message = BackendSyncErrorMessages.routeDeleteConflicts(
            listOf(
                SyncRouteDeleteResultResponseDto(
                    clientRouteId = "route-local-3",
                    status = "CONFLICT",
                    conflictCode = "SERVER_ROUTE_MISSING"
                ),
                SyncRouteDeleteResultResponseDto(
                    clientRouteId = "route-local-4",
                    status = "CONFLICT",
                    conflictCode = "CUSTOM_CODE"
                )
            )
        )

        assertTrue(message.contains("route-local-3: маршрут не найден на backend"))
        assertTrue(message.contains("route-local-4: backend вернул конфликт CUSTOM_CODE"))
    }

    @Test
    fun `applied without route returns clear error`() {
        assertEquals(
            "Backend подтвердил синхронизацию маршрута, но не вернул данные маршрута: route-local-5",
            BackendSyncErrorMessages.appliedWithoutRoute("route-local-5")
        )
    }
}
