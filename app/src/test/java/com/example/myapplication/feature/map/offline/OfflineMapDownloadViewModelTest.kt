package com.example.myapplication.feature.map.offline

import com.example.myapplication.data.offline.OfflineMapRegionRepository
import com.example.myapplication.model.OfflineMapRegion
import com.example.myapplication.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OfflineMapDownloadViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `loads saved regions and suggests next default name`() = runTest {
        val repository = FakeOfflineMapRegionRepository(
            initialRegions = listOf(testRegion(id = "region-1", name = "Ладога"))
        )
        val viewModel = OfflineMapDownloadViewModel(
            repository = repository,
            clock = { 10L },
            idFactory = { "region-2" }
        )

        advanceUntilIdle()

        assertEquals(listOf("Ладога"), viewModel.uiState.value.regions.map { it.name })
        assertEquals("Область 2", viewModel.uiState.value.draftName)
    }

    @Test
    fun `saveDownloadedRegion creates new region with draft name`() = runTest {
        val repository = FakeOfflineMapRegionRepository()
        val viewModel = OfflineMapDownloadViewModel(
            repository = repository,
            clock = { 100L },
            idFactory = { "region-new" }
        )
        advanceUntilIdle()

        viewModel.onDraftNameChange("Карельский перешеек")
        viewModel.saveDownloadedRegion(
            regionId = null,
            name = "Карельский перешеек",
            tileSource = "Mapnik",
            north = 61.0,
            east = 31.0,
            south = 60.0,
            west = 30.0,
            minZoom = 9,
            maxZoom = 11,
            tileCount = 42
        )
        advanceUntilIdle()

        val saved = repository.currentRegions.single()
        assertEquals("region-new", saved.id)
        assertEquals("Карельский перешеек", saved.name)
        assertEquals(42, saved.downloadedTileCount)
        assertEquals(100L, saved.createdAt)
        assertEquals(100L, saved.lastDownloadedAt)
        assertEquals("Область 2", viewModel.uiState.value.draftName)
    }

    @Test
    fun `saveDownloadedRegion updates existing region and preserves creation time`() = runTest {
        val repository = FakeOfflineMapRegionRepository(
            initialRegions = listOf(testRegion(id = "region-1", createdAt = 5L))
        )
        val viewModel = OfflineMapDownloadViewModel(
            repository = repository,
            clock = { 200L },
            idFactory = { "unused" }
        )
        advanceUntilIdle()

        viewModel.saveDownloadedRegion(
            regionId = "region-1",
            name = "Обновленная область",
            tileSource = "Mapnik",
            north = 62.0,
            east = 32.0,
            south = 60.0,
            west = 30.0,
            minZoom = 8,
            maxZoom = 12,
            tileCount = 100
        )
        advanceUntilIdle()

        val saved = repository.currentRegions.single()
        assertEquals("region-1", saved.id)
        assertEquals("Обновленная область", saved.name)
        assertEquals(5L, saved.createdAt)
        assertEquals(200L, saved.updatedAt)
        assertEquals(200L, saved.lastDownloadedAt)
    }

    @Test
    fun `deleteRegion removes saved region`() = runTest {
        val repository = FakeOfflineMapRegionRepository(
            initialRegions = listOf(testRegion(id = "region-1"))
        )
        val viewModel = OfflineMapDownloadViewModel(repository = repository)
        advanceUntilIdle()

        viewModel.deleteRegion(regionId = "region-1", regionName = "Область")
        advanceUntilIdle()

        assertEquals(emptyList<OfflineMapRegion>(), repository.currentRegions)
        assertEquals("Область \"Область\" удалена.", viewModel.uiState.value.message)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    private class FakeOfflineMapRegionRepository(
        initialRegions: List<OfflineMapRegion> = emptyList()
    ) : OfflineMapRegionRepository {
        private val regionState = MutableStateFlow(initialRegions)

        val currentRegions: List<OfflineMapRegion>
            get() = regionState.value

        override val regions: Flow<List<OfflineMapRegion>> = regionState

        override suspend fun getRegion(regionId: String): OfflineMapRegion? {
            return regionState.value.firstOrNull { it.id == regionId }
        }

        override suspend fun saveRegion(region: OfflineMapRegion) {
            regionState.value = regionState.value
                .filterNot { it.id == region.id }
                .plus(region)
                .sortedByDescending { it.updatedAt }
        }

        override suspend fun deleteRegion(regionId: String) {
            regionState.value = regionState.value.filterNot { it.id == regionId }
        }
    }

    private fun testRegion(
        id: String = "region",
        name: String = "Область",
        createdAt: Long = 1L
    ): OfflineMapRegion {
        return OfflineMapRegion(
            id = id,
            name = name,
            tileSource = "Mapnik",
            north = 61.0,
            east = 31.0,
            south = 60.0,
            west = 30.0,
            minZoom = 9,
            maxZoom = 11,
            tileCount = 12,
            downloadedTileCount = 12,
            createdAt = createdAt,
            updatedAt = createdAt,
            lastDownloadedAt = createdAt
        )
    }
}
