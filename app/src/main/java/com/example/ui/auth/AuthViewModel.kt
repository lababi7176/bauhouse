package com.example.ui.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.repository.AuthRepository
import com.example.data.repository.UserRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data class Unauthenticated(val errorMessage: String? = null) : AuthSessionState
    data class Authenticated(
        val user: User,
        val isAdminAccount: Boolean,
        val previewAsClient: Boolean = false
    ) : AuthSessionState {
        val showAdminExperience: Boolean
            get() = isAdminAccount && !previewAsClient
    }
}

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Loading)
    val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    private val _isSigningIn = MutableStateFlow(false)
    val isSigningIn: StateFlow<Boolean> = _isSigningIn.asStateFlow()

    init {
        observeAuthChanges()
    }

    private fun observeAuthChanges() {
        viewModelScope.launch {
            authRepository.authStateFlow().collect { firebaseUser ->
                if (firebaseUser == null) {
                    _sessionState.value = AuthSessionState.Unauthenticated()
                } else {
                    resolveUserSession(firebaseUser)
                }
            }
        }
    }

    fun signInWithEmail(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _sessionState.value = AuthSessionState.Unauthenticated("Inserisci email e password.")
            return
        }
        _isSigningIn.value = true
        authRepository.signInWithEmail(
            email = email,
            password = password,
            onAuthSuccess = { user ->
                _isSigningIn.value = false
                viewModelScope.launch { resolveUserSession(user) }
            },
            onAuthError = { message ->
                _isSigningIn.value = false
                _sessionState.value = AuthSessionState.Unauthenticated(errorMessage = message)
            },
            scope = viewModelScope
        )
    }

    fun registerWithEmail(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _sessionState.value = AuthSessionState.Unauthenticated("Inserisci email e password.")
            return
        }
        if (password.length < 6) {
            _sessionState.value = AuthSessionState.Unauthenticated("La password deve avere almeno 6 caratteri.")
            return
        }
        _isSigningIn.value = true
        authRepository.registerWithEmail(
            email = email,
            password = password,
            onAuthSuccess = { user ->
                _isSigningIn.value = false
                viewModelScope.launch { resolveUserSession(user) }
            },
            onAuthError = { message ->
                _isSigningIn.value = false
                _sessionState.value = AuthSessionState.Unauthenticated(errorMessage = message)
            },
            scope = viewModelScope
        )
    }

    fun attemptAutoSignIn(context: Context) {
        val credentialManager = CredentialManager.create(context)
        authRepository.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { user ->
                viewModelScope.launch { resolveUserSession(user) }
            },
            onUnauthenticated = {
                if (authRepository.currentUser == null) {
                    _sessionState.value = AuthSessionState.Unauthenticated()
                }
            },
            scope = viewModelScope
        )
    }

    fun signInWithGoogle(context: Context) {
        _isSigningIn.value = true
        val credentialManager = CredentialManager.create(context)
        authRepository.onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { user ->
                _isSigningIn.value = false
                viewModelScope.launch { resolveUserSession(user) }
            },
            onAuthError = { message ->
                _isSigningIn.value = false
                _sessionState.value = AuthSessionState.Unauthenticated(errorMessage = message)
            },
            scope = viewModelScope,
            onAuthCancelled = {
                _isSigningIn.value = false
            }
        )
    }

    private suspend fun resolveUserSession(firebaseUser: FirebaseUser) {
        _sessionState.value = AuthSessionState.Loading
        val profileResult = userRepository.ensureClientProfile(firebaseUser)
        val isAdminByWhitelist = userRepository.checkIsAdminAccount(firebaseUser)
        profileResult.fold(
            onSuccess = { profile ->
                val isAdmin = isAdminByWhitelist || profile.roleEnum == UserRole.ADMIN
                _sessionState.value = AuthSessionState.Authenticated(
                    user = profile,
                    isAdminAccount = isAdmin,
                    previewAsClient = false
                )
            },
            onFailure = { error ->
                _sessionState.value = AuthSessionState.Unauthenticated(
                    errorMessage = error.localizedMessage ?: "Errore durante il caricamento del profilo."
                )
            }
        )
    }

    fun toggleAdminClientPreview() {
        val current = _sessionState.value as? AuthSessionState.Authenticated ?: return
        if (!current.isAdminAccount) return
        _sessionState.value = current.copy(previewAsClient = !current.previewAsClient)
    }

    fun signOut(context: Context) {
        val credentialManager = CredentialManager.create(context)
        authRepository.signOut(
            credentialManager = credentialManager,
            scope = viewModelScope,
            onSignOutComplete = {
                _sessionState.value = AuthSessionState.Unauthenticated()
            }
        )
    }
}

