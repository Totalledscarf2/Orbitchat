package com.example.core.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class OrbitUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Explorador ORBIT",
    val orbitHandle: String = "@orbit",
    val activeAestheticId: String = "frutiger_aero",
    val searchTokensRemaining: Long = 60L,
    val totalSearchesUsed: Long = 0L,
    val preferredModelId: String = "gemini-4-hydrogen",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IntelligenceConversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Nueva conversación",
    val modelId: String = "gemini-4-hydrogen",
    val modelName: String = "Gemini 4 Hydrogen",
    val provider: String = "firebase_ai",
    val temperature: Double = 0.7,
    val maxTokens: Long = 2048L,
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    val totalTokensUsed: Long = 0L,
    val estimatedCostUsd: Double = 0.0,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IntelligenceMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = "",
    val modelId: String = "",
    val searchMode: String = "none",
    val searchTokensSpent: Long = 0L,
    val sourcesJson: String = "[]",
    val hasAttachment: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SearchTokenLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val query: String = "",
    val mode: String = "busca",
    val tokensCharged: Long = 1L,
    val status: String = "completed",
    val resultCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AtelierAestheticDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val subtitle: String = "",
    val originSummary: String = "",
    val visualPhilosophy: String = "",
    val sourceAttribution: String = "",
    val packagePayloadJson: String = "{}",
    val installed: Boolean = false,
    val published: Boolean = false,
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SingulusIdentity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val archetype: String = "",
    val bio: String = "",
    val backstory: String = "",
    val traits: List<String> = emptyList(),
    val temperament: String = "",
    val humorStyle: String = "",
    val values: String = "",
    val interests: String = "",
    val communicationStyle: String = "",
    val vocabularyStyle: String = "",
    val language: String = "Español",
    val goals: String = "",
    val relationships: String = "",
    val boundaries: String = "",
    val appearanceDescription: String = "",
    val clothingStyle: String = "",
    val hairStyle: String = "",
    val facialFeatures: String = "",
    val expression: String = "",
    val portraitBase64: String = "",
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SingulusMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val identityId: String = "",
    val kind: String = "memory",
    val content: String = "",
    val importance: Long = 3L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrbitCollectionItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pillar: String = "intelligence",
    val refId: String = "",
    val title: String = "",
    val subtitle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
