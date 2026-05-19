package com.example.myapplication.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class BackendApiFactoryTest {

    @Test
    fun `backend candidates keep primary first and normalize trailing slashes`() {
        val candidates = backendBaseUrlCandidates(
            primaryBaseUrl = "http://10.0.2.2:8080",
            fallbackBaseUrls = "http://10.0.2.2:8080/, http://127.0.0.1:8080"
        )

        assertEquals(
            listOf(
                "http://10.0.2.2:8080/",
                "http://127.0.0.1:8080/"
            ),
            candidates
        )
    }

    @Test
    fun `backend candidates ignore blank and invalid fallback urls`() {
        val candidates = backendBaseUrlCandidates(
            primaryBaseUrl = "http://example.test:8080/api",
            fallbackBaseUrls = " ,not a url,http://127.0.0.1:8080/"
        )

        assertEquals(
            listOf(
                "http://example.test:8080/api/",
                "http://127.0.0.1:8080/"
            ),
            candidates
        )
    }
}
