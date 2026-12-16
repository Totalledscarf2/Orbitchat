package com.example.core

import android.content.Context
import com.example.core.ai.GeminiAiService
import com.example.core.firebase.OrbitFirestoreRepository
import com.example.core.local.AtelierLocalStore
import com.example.core.local.CodeAppsLocalStore
import com.example.core.local.CustomizationStore
import com.example.core.local.IntelligenceLocalStore
import com.example.core.local.OrbitLocalDatabase
import com.example.core.local.OrbitKeyVault
import com.example.core.local.PosterLocalStore
import com.example.core.local.SingulusLocalStore
import com.example.core.local.SmartMemoryLocalStore
import com.example.core.local.WallpaperLibraryStore
import com.example.core.network.OpenRouterClient
import com.example.core.network.OrbitModelCatalog
import com.example.core.network.SecretsConfig
import com.example.core.network.SpotifyRepository
import com.example.core.network.TavilyClient

class OrbitContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val keyVault: OrbitKeyVault = SecretsConfig.init(appContext)
    val firestoreRepo: OrbitFirestoreRepository by lazy { OrbitFirestoreRepository(appContext) }
    val localDb: OrbitLocalDatabase by lazy { OrbitLocalDatabase.getInstance(appContext) }
    val customizationStore: CustomizationStore by lazy { CustomizationStore(appContext) }
    val wallpaperStore: WallpaperLibraryStore by lazy { WallpaperLibraryStore(appContext) }
    val posterStore: PosterLocalStore by lazy { PosterLocalStore(appContext) }
    val atelierStore: AtelierLocalStore by lazy { AtelierLocalStore(appContext) }
    val singulusStore: SingulusLocalStore by lazy { SingulusLocalStore(appContext) }
    val intelligenceStore: IntelligenceLocalStore by lazy { IntelligenceLocalStore(appContext) }
    val codeAppsStore: CodeAppsLocalStore by lazy { CodeAppsLocalStore(appContext) }
    val memoryStore: SmartMemoryLocalStore by lazy { SmartMemoryLocalStore(appContext) }
    val geminiAi: GeminiAiService by lazy { GeminiAiService() }
    val tavilyClient: TavilyClient by lazy { TavilyClient() }
    val openRouterClient: OpenRouterClient by lazy { OpenRouterClient(tavilyClient) }
    val aiModelCatalog: OrbitModelCatalog by lazy { OrbitModelCatalog(geminiAi, openRouterClient, localDb.aiModelDao()) }
    val spotifyRepo: SpotifyRepository by lazy { SpotifyRepository(appContext) }
}
