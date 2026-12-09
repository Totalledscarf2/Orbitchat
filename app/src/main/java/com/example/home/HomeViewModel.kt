package com.example.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.OrbitContainer
import com.example.core.firebase.IntelligenceConversation
import com.example.core.firebase.OrbitCollectionItem
import com.example.core.firebase.OrbitUserProfile
import com.example.core.firebase.SingulusIdentity
import com.example.core.network.OrbitIntegrationStatus
import com.example.core.network.SecretsConfig
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val container: OrbitContainer,
    private val currentUserId: String?,
    private val initialDisplayName: String?,
    private val initialEmail: String?
) : ViewModel() {

    val integrationStatus: StateFlow<OrbitIntegrationStatus> = SecretsConfig.statusFlow

    val isSignedIn: Boolean get() = !currentUserId.isNullOrBlank()

    val profile: StateFlow<OrbitUserProfile?> = (
        if (currentUserId.isNullOrBlank()) flowOf(null)
        else container.firestoreRepo.observeUserProfile(currentUserId)
            .catch { err ->
                if (err is CancellationException && extractFirestore(err) == null) throw err
                emit(null)
            }
        )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val recentConversations: StateFlow<List<IntelligenceConversation>> = (
        if (currentUserId.isNullOrBlank()) container.intelligenceStore.conversationsFlow
        else container.firestoreRepo.observeConversations(currentUserId)
            .catch { err ->
                if (err is CancellationException && extractFirestore(err) == null) throw err
                emit(emptyList())
            }
        )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val identities: StateFlow<List<SingulusIdentity>> = (
        if (currentUserId.isNullOrBlank()) container.singulusStore.identitiesFlow
        else container.firestoreRepo.observeIdentities(currentUserId)
            .catch { err ->
                if (err is CancellationException && extractFirestore(err) == null) throw err
                emit(emptyList())
            }
        )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val collections: StateFlow<List<OrbitCollectionItem>> = (
        if (currentUserId.isNullOrBlank()) flowOf(emptyList())
        else container.firestoreRepo.observeCollections(currentUserId)
            .catch { err ->
                if (err is CancellationException && extractFirestore(err) == null) throw err
                emit(emptyList())
            }
        )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        if (!currentUserId.isNullOrBlank()) {
            viewModelScope.launch {
                container.firestoreRepo.ensureUserProfile(initialDisplayName, initialEmail)
            }
        }
    }

    fun removeCollectionItem(itemId: String) {
        if (currentUserId.isNullOrBlank()) return
        viewModelScope.launch {
            container.firestoreRepo.removeFromCollection(itemId)
        }
    }

    private fun extractFirestore(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()

    companion object {
        fun provideFactory(
            container: OrbitContainer,
            userId: String?,
            displayName: String?,
            email: String?
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(container, userId, displayName, email) }
        }
    }
}
