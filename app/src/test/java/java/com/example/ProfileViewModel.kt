package com.example

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.db.AppDatabase
import com.example.db.ProfileRepository
import com.example.db.UserProfile
import com.example.db.UserWidgetState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface NavigationState {
    object Permissions : NavigationState
    object BootDiagnostics : NavigationState
    object ProfileSelection : NavigationState
    object CreateProfile : NavigationState
    data class EnterPassword(val profile: UserProfile) : NavigationState
    object MainApp : NavigationState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val repository = ProfileRepository(db.userDao())

    val allProfiles: StateFlow<List<UserProfile>> = repository.allProfiles
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _currentNavigationState = MutableStateFlow<NavigationState>(NavigationState.Permissions)
    val currentNavigationState: StateFlow<NavigationState> = _currentNavigationState.asStateFlow()

    private val _activeUser = MutableStateFlow<UserProfile?>(null)
    val activeUser: StateFlow<UserProfile?> = _activeUser.asStateFlow()

    // Dynamically retrieve the widget state for the active user
    val activeUserWidgetState: StateFlow<UserWidgetState?> = _activeUser
        .flatMapLatest { user ->
            if (user != null) {
                repository.getWidgetStateFlow(user.id)
            } else {
                flowOf(null)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    // Store permissions status for diagnostics display
    private val _cameraPermissionGranted = MutableStateFlow(false)
    val cameraPermissionGranted = _cameraPermissionGranted.asStateFlow()

    private val _audioPermissionGranted = MutableStateFlow(false)
    val audioPermissionGranted = _audioPermissionGranted.asStateFlow()

    private val _notificationsPermissionGranted = MutableStateFlow(false)
    val notificationsPermissionGranted = _notificationsPermissionGranted.asStateFlow()

    private val _locationPermissionGranted = MutableStateFlow(false)
    val locationPermissionGranted = _locationPermissionGranted.asStateFlow()

    fun updatePermissionsStatus(
        camera: Boolean,
        audio: Boolean,
        notifications: Boolean,
        location: Boolean
    ) {
        _cameraPermissionGranted.value = camera
        _audioPermissionGranted.value = audio
        _notificationsPermissionGranted.value = notifications
        _locationPermissionGranted.value = location
    }

    fun navigateTo(state: NavigationState) {
        _currentNavigationState.value = state
    }

    fun selectProfileToLogin(profile: UserProfile) {
        _currentNavigationState.value = NavigationState.EnterPassword(profile)
    }

    fun createAndLoginProfile(
        username: String,
        pword: String,
        avatar: Int,
        customUri: String? = null,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            if (username.isBlank() || pword.isBlank()) {
                onError("El usuario y la contraseña no pueden estar vacíos")
                return@launch
            }
            val existing = repository.getProfileByUsername(username.trim())
            if (existing != null) {
                onError("El nombre de usuario ya existe")
                return@launch
            }
            val newProfile = UserProfile(
                username = username.trim(),
                password = pword.trim(),
                avatarPreset = avatar,
                customAvatarUri = customUri
            )
            val id = repository.insertProfile(newProfile)
            val addedProfile = newProfile.copy(id = id.toInt())
            _activeUser.value = addedProfile
            _currentNavigationState.value = NavigationState.MainApp
            onSuccess()
        }
    }

    fun attemptLogin(profile: UserProfile, pword: String, onSuccess: () -> Unit, onError: () -> Unit) {
        viewModelScope.launch {
            if (profile.password.trim() == pword.trim()) {
                _activeUser.value = profile
                _currentNavigationState.value = NavigationState.MainApp
                onSuccess()
            } else {
                onError()
            }
        }
    }

    fun updateProfile(editedProfile: UserProfile) {
        viewModelScope.launch {
            repository.updateProfile(editedProfile)
            _activeUser.value = editedProfile
        }
    }

    fun deleteProfile(profile: UserProfile) {
        viewModelScope.launch {
            repository.deleteProfile(profile)
            if (_activeUser.value?.id == profile.id) {
                logout()
            }
        }
    }

    fun toggleBetaWidget(userId: Int, isEnabled: Boolean) {
        viewModelScope.launch {
            val currentState = repository.getWidgetState(userId)
            if (currentState != null) {
                repository.updateWidgetState(currentState.copy(isBetaWidgetAdded = isEnabled))
            } else {
                repository.updateWidgetState(UserWidgetState(userId = userId, isBetaWidgetAdded = isEnabled))
            }
        }
    }

    fun logout() {
        _activeUser.value = null
        viewModelScope.launch {
            val count = allProfiles.value.size
            if (count > 0) {
                _currentNavigationState.value = NavigationState.ProfileSelection
            } else {
                _currentNavigationState.value = NavigationState.CreateProfile
            }
        }
    }
}
