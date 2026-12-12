package com.example.core.firebase

import android.util.Log
import com.example.core.local.PosterLocalStore
import com.example.core.local.SmartMemoryConfig
import com.example.core.local.SmartMemoryLocalStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Coordinates real-time Firestore cloud synchronization for Smart Memory entries,
 * Global Prompt preferences, and Atelier Posters projects/collections while keeping
 * local stores updated as reactive offline-ready mirrors.
 */
object OrbitCloudSyncCoordinator {
    private const val TAG = "OrbitCloudSync"

    fun startPostersSync(
        scope: CoroutineScope,
        uid: String,
        posterStore: PosterLocalStore,
        firestoreRepo: OrbitFirestoreRepository
    ) {
        scope.launch {
            var seededLocalProjects = false
            firestoreRepo.observePosters(uid)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Posters stream stopped: ${error.localizedMessage}")
                }
                .collect { cloudProjects ->
                    if (!seededLocalProjects) {
                        seededLocalProjects = true
                        val localProjects = posterStore.getCurrentProjects()
                        val cloudIds = cloudProjects.map { it.id }.toSet()
                        val localOnly = localProjects.filter { it.id !in cloudIds }
                        if (localOnly.isNotEmpty()) {
                            localOnly.forEach { proj ->
                                firestoreRepo.savePoster(proj)
                            }
                            posterStore.replaceAllProjectsFromCloud(cloudProjects + localOnly)
                            return@collect
                        }
                    }
                    posterStore.replaceAllProjectsFromCloud(cloudProjects)
                }
        }

        scope.launch {
            var seededLocalCols = false
            firestoreRepo.observePosterCollections(uid)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "PosterCollections stream stopped: ${error.localizedMessage}")
                }
                .collect { cloudCols ->
                    if (!seededLocalCols) {
                        seededLocalCols = true
                        val localCols = posterStore.getCurrentCollections()
                        val cloudIds = cloudCols.map { it.id }.toSet()
                        val localOnly = localCols.filter { it.id !in cloudIds }
                        if (localOnly.isNotEmpty()) {
                            localOnly.forEach { col ->
                                firestoreRepo.savePosterCollection(col)
                            }
                            posterStore.replaceAllCollectionsFromCloud(cloudCols + localOnly)
                            return@collect
                        }
                    }
                    posterStore.replaceAllCollectionsFromCloud(cloudCols)
                }
        }
    }

    fun startSmartMemorySync(
        scope: CoroutineScope,
        uid: String,
        memoryStore: SmartMemoryLocalStore,
        firestoreRepo: OrbitFirestoreRepository
    ) {
        scope.launch {
            var seededLocalMemories = false
            firestoreRepo.observeSmartMemories(uid)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "SmartMemory stream stopped: ${error.localizedMessage}")
                }
                .collect { cloudMemories ->
                    if (!seededLocalMemories) {
                        seededLocalMemories = true
                        val localMemories = memoryStore.getCurrentMemories()
                        val cloudIds = cloudMemories.map { it.id }.toSet()
                        val localOnly = localMemories.filter { it.id !in cloudIds }
                        if (localOnly.isNotEmpty()) {
                            localOnly.forEach { entry ->
                                firestoreRepo.saveSmartMemory(entry)
                            }
                            memoryStore.replaceAllFromCloud(cloudMemories + localOnly)
                            return@collect
                        }
                    }
                    memoryStore.replaceAllFromCloud(cloudMemories)
                }
        }

        scope.launch {
            var seededLocalConfig = false
            firestoreRepo.observeSmartMemoryConfig(uid)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "SmartMemoryConfig stream stopped: ${error.localizedMessage}")
                }
                .collect { cloudConfig ->
                    if (cloudConfig == null) {
                        if (!seededLocalConfig) {
                            seededLocalConfig = true
                            val localConfig = memoryStore.getCurrentConfig()
                            if (localConfig != SmartMemoryConfig()) {
                                firestoreRepo.saveSmartMemoryConfig(localConfig)
                            }
                        }
                    } else {
                        seededLocalConfig = true
                        memoryStore.replaceConfigFromCloud(cloudConfig)
                    }
                }
        }
    }
}
