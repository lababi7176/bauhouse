package com.example.ui.admin

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BauHousePricingDefaults
import com.example.data.model.Booking
import com.example.data.model.DailyCapacity
import com.example.data.model.Dog
import com.example.data.model.ServicePlan
import com.example.data.remote.unwrapFirestoreThrowable
import com.example.data.repository.BookingRepository
import com.example.data.repository.CatalogRepository
import com.example.data.repository.DogRepository
import com.example.ui.client.UiState
import com.example.ui.components.UiFormatters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModel(
    private val currentUserId: String,
    private val catalogRepository: CatalogRepository,
    val bookingRepository: BookingRepository,
    val dogRepository: DogRepository
) : ViewModel() {

    private companion object {
        const val TAG = "AdminViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private val _selectedDate = MutableStateFlow(UiFormatters.todayIsoString())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    val selectedDateCapacity: StateFlow<DailyCapacity> = _selectedDate
        .flatMapLatest { date ->
            bookingRepository.observeDailyCapacity(date)
                .catch { error ->
                    val root = unwrapFirestoreThrowable(error)
                    Log.w(TAG, "Error observing capacity for $date", root)
                    emit(DailyCapacity(dateString = date))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DailyCapacity(dateString = _selectedDate.value)
        )

    val allBookings: StateFlow<UiState<List<Booking>>> = bookingRepository.observeAllBookings()
        .map<List<Booking>, UiState<List<Booking>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreThrowable(error)
            Log.w(TAG, "Error observing all bookings", root)
            emit(UiState.Error(root.localizedMessage ?: "Impossibile caricare le prenotazioni."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val allDogs: StateFlow<UiState<List<Dog>>> = dogRepository.observeAllDogs()
        .map<List<Dog>, UiState<List<Dog>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreThrowable(error)
            Log.w(TAG, "Error observing all dogs", root)
            emit(UiState.Error(root.localizedMessage ?: "Impossibile caricare l'anagrafica cani."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val allPlans: StateFlow<UiState<List<ServicePlan>>> =
        catalogRepository.observeServicePlans(activeOnly = false)
            .map<List<ServicePlan>, UiState<List<ServicePlan>>> { list ->
                UiState.Success(list.ifEmpty { BauHousePricingDefaults.defaultCatalog() })
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                Log.w(TAG, "Error observing plans", root)
                emit(UiState.Error(root.localizedMessage ?: "Impossibile caricare il listino."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    init {
        viewModelScope.launch {
            catalogRepository.initializeDefaultCatalogIfEmpty()
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun selectDate(dateString: String) {
        _selectedDate.value = dateString
    }

    fun updateCapacityForSelectedDate(maxDaycare: Int, maxBoarding: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            val current = selectedDateCapacity.value
            val updated = current.copy(
                dateString = _selectedDate.value,
                maxDaycareSpots = maxDaycare.coerceIn(current.bookedDaycareSpots, 500),
                maxBoardingSpots = maxBoarding.coerceIn(current.bookedBoardingSpots, 500)
            )
            bookingRepository.saveDailyCapacity(updated)
                .onSuccess { _feedbackMessage.value = "Capienza aggiornata per ${UiFormatters.formatDateItalian(_selectedDate.value)}." }
                .onFailure { e -> _feedbackMessage.value = e.localizedMessage ?: "Errore salvataggio capienza." }
            _isBusy.value = false
        }
    }

    fun confirmBooking(bookingId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            bookingRepository.confirmBooking(bookingId)
                .onSuccess { _feedbackMessage.value = "Prenotazione confermata." }
                .onFailure { e -> _feedbackMessage.value = e.localizedMessage ?: "Errore conferma." }
            _isBusy.value = false
        }
    }

    fun cancelOrRejectBooking(booking: Booking, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            bookingRepository.cancelBookingAsAdmin(booking)
                .onSuccess {
                    _feedbackMessage.value = "Prenotazione rifiutata/annullata e posti liberati."
                    onDone()
                }
                .onFailure { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Errore annullamento."
                }
            _isBusy.value = false
        }
    }

    fun submitDailyReport(
        booking: Booking,
        reportNote: String,
        photoUri: Uri?,
        mimeType: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            bookingRepository.submitDailyReport(booking, reportNote, photoUri, mimeType)
                .onSuccess {
                    _feedbackMessage.value = "Diario giornaliero inviato a ${booking.userName}!"
                    onDone()
                }
                .onFailure { e ->
                    _feedbackMessage.value = e.localizedMessage ?: "Errore invio diario giornaliero."
                }
            _isBusy.value = false
        }
    }

    fun saveServicePlan(plan: ServicePlan) {
        viewModelScope.launch {
            _isBusy.value = true
            catalogRepository.saveServicePlan(plan)
                .onSuccess { _feedbackMessage.value = "Tariffa '${plan.title}' salvata." }
                .onFailure { e -> _feedbackMessage.value = e.localizedMessage ?: "Errore salvataggio tariffa." }
            _isBusy.value = false
        }
    }

    fun togglePlanActive(planId: String, active: Boolean) {
        viewModelScope.launch {
            catalogRepository.togglePlanActive(planId, active)
                .onFailure { e -> _feedbackMessage.value = e.localizedMessage ?: "Errore aggiornamento stato." }
        }
    }

    fun seedDefaultCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            catalogRepository.initializeDefaultCatalogIfEmpty()
                .onSuccess { seeded ->
                    _feedbackMessage.value = if (seeded) {
                        "Listino Ossona inizializzato con 7 tariffe."
                    } else {
                        "Il listino contiene già delle voci."
                    }
                }
                .onFailure { e -> _feedbackMessage.value = e.localizedMessage ?: "Errore inizializzazione listino." }
            _isBusy.value = false
        }
    }
}
