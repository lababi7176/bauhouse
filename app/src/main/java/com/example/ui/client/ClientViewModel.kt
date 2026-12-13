package com.example.ui.client

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BauHousePricingDefaults
import com.example.data.model.Booking
import com.example.data.model.DailyCapacity
import com.example.data.model.Dog
import com.example.data.model.ServicePlan
import com.example.data.model.ServiceType
import com.example.data.model.User
import com.example.data.model.UserSubscription
import com.example.data.remote.unwrapFirestoreThrowable
import com.example.data.repository.BookingRepository
import com.example.data.repository.CatalogRepository
import com.example.data.repository.DogRepository
import com.example.data.repository.UserRepository
import com.example.ui.components.UiFormatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class ClientViewModel(
    private val currentUserId: String,
    private val userRepository: UserRepository,
    val dogRepository: DogRepository,
    private val catalogRepository: CatalogRepository,
    val bookingRepository: BookingRepository
) : ViewModel() {

    private companion object {
        const val TAG = "ClientViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private val todayIso = UiFormatters.todayIsoString()
    private val horizonIso = UiFormatters.addDaysToIso(todayIso, 60)

    val userProfile: StateFlow<UiState<User?>> = userRepository.observeUser(currentUserId)
        .map<User?, UiState<User?>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreThrowable(error)
            Log.w(TAG, "Error observing user", root)
            emit(UiState.Error(root.localizedMessage ?: "Impossibile caricare il profilo."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val dogs: StateFlow<UiState<List<Dog>>> = dogRepository.observeDogsForOwner(currentUserId)
        .map<List<Dog>, UiState<List<Dog>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreThrowable(error)
            Log.w(TAG, "Error observing dogs", root)
            emit(UiState.Error(root.localizedMessage ?: "Impossibile caricare i tuoi cani."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val subscriptions: StateFlow<UiState<List<UserSubscription>>> =
        catalogRepository.observeUserSubscriptions(currentUserId)
            .map<List<UserSubscription>, UiState<List<UserSubscription>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                Log.w(TAG, "Error observing subscriptions", root)
                emit(UiState.Error(root.localizedMessage ?: "Impossibile caricare gli abbonamenti."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val bookings: StateFlow<UiState<List<Booking>>> =
        bookingRepository.observeClientBookings(currentUserId)
            .map<List<Booking>, UiState<List<Booking>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                Log.w(TAG, "Error observing bookings", root)
                emit(UiState.Error(root.localizedMessage ?: "Impossibile caricare le prenotazioni."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val catalog: StateFlow<UiState<List<ServicePlan>>> =
        catalogRepository.observeServicePlans(activeOnly = true)
            .map<List<ServicePlan>, UiState<List<ServicePlan>>> { list ->
                UiState.Success(list.ifEmpty { BauHousePricingDefaults.defaultCatalog() })
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                Log.w(TAG, "Error observing catalog", root)
                emit(UiState.Error(root.localizedMessage ?: "Impossibile caricare il listino."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val capacityMap: StateFlow<Map<String, DailyCapacity>> =
        bookingRepository.observeCapacityRange(todayIso, horizonIso)
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                Log.w(TAG, "Error observing capacity", root)
                emit(emptyMap())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyMap())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun updateProfile(fullName: String, phone: String, emergencyContact: String) {
        viewModelScope.launch {
            _isBusy.value = true
            userRepository.updateProfile(fullName, phone, emergencyContact)
                .onSuccess { _feedbackMessage.value = "Profilo aggiornato con successo." }
                .onFailure { e -> _feedbackMessage.value = e.localizedMessage ?: "Errore salvataggio profilo." }
            _isBusy.value = false
        }
    }

    fun saveDogWithAttachments(
        dog: Dog,
        photoUri: Uri?,
        photoMimeType: String?,
        bookletUri: Uri?,
        bookletMimeType: String?,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                var finalPhotoUrl = dog.photoUrl
                var finalBookletUrl = dog.healthBookletUrl
                val tempDogId = dog.id.ifBlank { "new_${System.currentTimeMillis()}" }

                if (photoUri != null) {
                    val photoResult = dogRepository.uploadDogPhoto(tempDogId, photoUri, photoMimeType)
                    photoResult.onSuccess { finalPhotoUrl = it }
                        .onFailure {
                            _feedbackMessage.value = "Foto non caricata su Storage (verifica Firebase Storage): salvo i dati del cane."
                        }
                }
                if (bookletUri != null) {
                    val bookletResult = dogRepository.uploadHealthBooklet(tempDogId, bookletUri, bookletMimeType)
                    bookletResult.onSuccess { finalBookletUrl = it }
                        .onFailure {
                            _feedbackMessage.value = "Libretto non caricato su Storage (verifica Firebase Storage): salvo i dati del cane."
                        }
                }

                dogRepository.saveDog(
                    dog.copy(
                        ownerId = currentUserId,
                        photoUrl = finalPhotoUrl,
                        healthBookletUrl = finalBookletUrl
                    )
                ).onSuccess {
                    if (_feedbackMessage.value == null) {
                        _feedbackMessage.value = "Scheda di ${dog.name} salvata."
                    }
                    onSaved()
                }.onFailure { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Errore salvataggio cane."
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteDog(dogId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            dogRepository.deleteDog(dogId)
                .onSuccess {
                    _feedbackMessage.value = "Profilo cane rimosso."
                    onDeleted()
                }
                .onFailure { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Impossibile eliminare il cane."
                }
            _isBusy.value = false
        }
    }

    fun createBooking(
        userName: String,
        dog: Dog,
        serviceType: ServiceType,
        startDate: String,
        endDate: String,
        extraMedication: Boolean,
        notes: String,
        subscriptionId: String?,
        catalogPlans: List<ServicePlan>,
        onBooked: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val totalCents = bookingRepository.calculateTotalPriceCents(
                serviceType = serviceType,
                dogSize = dog.sizeEnum,
                startDate = startDate,
                endDate = endDate,
                extraMedication = extraMedication,
                useSubscription = !subscriptionId.isNullOrBlank(),
                catalog = catalogPlans
            )
            val booking = Booking(
                userId = currentUserId,
                userName = userName.ifBlank { "Cliente" },
                dogId = dog.id,
                dogName = dog.name,
                dogSize = dog.sizeEnum.name,
                serviceType = serviceType.name,
                startDate = startDate,
                endDate = endDate,
                paidWithSubscriptionId = subscriptionId,
                totalPriceCents = totalCents,
                extraMedication = extraMedication,
                notes = notes.trim()
            )
            bookingRepository.createBookingWithTransaction(booking, subscriptionId)
                .onSuccess {
                    _feedbackMessage.value = "Prenotazione inviata! In attesa di conferma da BauHouse Ossona."
                    onBooked()
                }
                .onFailure { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Errore nella prenotazione."
                }
            _isBusy.value = false
        }
    }

    fun cancelPendingBooking(bookingId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            bookingRepository.cancelPendingBookingAsClient(bookingId)
                .onSuccess { _feedbackMessage.value = "Prenotazione annullata." }
                .onFailure { e -> _feedbackMessage.value = e.localizedMessage ?: "Impossibile annullare." }
            _isBusy.value = false
        }
    }

    fun purchaseSubscription(plan: ServicePlan) {
        viewModelScope.launch {
            _isBusy.value = true
            catalogRepository.purchaseSubscription(plan)
                .onSuccess {
                    _feedbackMessage.value = "${plan.title} attivato con ${plan.creditsIncluded} ingressi!"
                }
                .onFailure { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Impossibile attivare l'abbonamento."
                }
            _isBusy.value = false
        }
    }
}
