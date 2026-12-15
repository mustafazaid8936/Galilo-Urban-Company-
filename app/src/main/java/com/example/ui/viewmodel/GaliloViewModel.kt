package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BookingStatus
import com.example.data.model.CleaningBooking
import com.example.data.model.CleaningService
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.ServiceCatalog
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.GaliloRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class BookingDraft(
    val service: CleaningService = ServiceCatalog.services.first(),
    val selectedDate: String = defaultDateOptions().first().value,
    val selectedTime: String = ServiceCatalog.timeSlots[1],
    val address: String = "",
    val notes: String = ""
)

data class DateOption(
    val chipLabel: String,
    val value: String
)

fun defaultDateOptions(): List<DateOption> {
    val labelFmt = SimpleDateFormat("EEE, dd MMM", Locale.ENGLISH)
    val valueFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    return List(7) { offset ->
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
        val chip = when (offset) {
            0 -> "Today"
            1 -> "Tomorrow"
            else -> labelFmt.format(cal.time)
        }
        DateOption(chipLabel = chip, value = valueFmt.format(cal.time))
    }
}

class GaliloViewModel(
    private val repository: GaliloRepository,
    val currentUserId: String
) : ViewModel() {

    val isVerifiedAdmin: Boolean = repository.isVerifiedAdmin()

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .toUiState("Failed to load profile")

    val customerBookingsState: StateFlow<UiState<List<CleaningBooking>>> =
        repository.observeCustomerBookings(currentUserId)
            .toUiState("Failed to load your bookings")

    val partnerBookingsState: StateFlow<UiState<List<CleaningBooking>>> =
        repository.observePartnerBookings(currentUserId, includeAllForAdmin = isVerifiedAdmin)
            .toUiState("Failed to load partner orders")

    val adminBookingsState: StateFlow<UiState<List<CleaningBooking>>> =
        repository.observeAllBookingsAdmin(currentUserId, isAdmin = isVerifiedAdmin)
            .toUiState("Failed to load admin bookings")

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> =
        repository.observeAllUsersAdmin(currentUserId, isAdmin = isVerifiedAdmin)
            .toUiState("Failed to load customer directory")

    private val _bookingDraft = MutableStateFlow(BookingDraft())
    val bookingDraft: StateFlow<BookingDraft> = _bookingDraft.asStateFlow()

    private val _confirmedBooking = MutableStateFlow<CleaningBooking?>(null)
    val confirmedBooking: StateFlow<CleaningBooking?> = _confirmedBooking.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _showProfileEditor = MutableStateFlow(false)
    val showProfileEditor: StateFlow<Boolean> = _showProfileEditor.asStateFlow()

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun openProfileEditor(open: Boolean) {
        _showProfileEditor.value = open
    }

    fun selectServiceForBooking(service: CleaningService, fallbackAddress: String) {
        _bookingDraft.update { current ->
            current.copy(
                service = service,
                address = current.address.ifBlank { fallbackAddress }
            )
        }
    }

    fun updateDraftService(service: CleaningService) {
        _bookingDraft.update { it.copy(service = service) }
    }

    fun updateDraftDate(dateValue: String) {
        _bookingDraft.update { it.copy(selectedDate = dateValue) }
    }

    fun updateDraftTime(timeSlot: String) {
        _bookingDraft.update { it.copy(selectedTime = timeSlot) }
    }

    fun updateDraftAddress(address: String) {
        _bookingDraft.update { it.copy(address = address) }
    }

    fun updateDraftNotes(notes: String) {
        _bookingDraft.update { it.copy(notes = notes) }
    }

    fun clearConfirmedBooking() {
        _confirmedBooking.value = null
    }

    fun saveRegistrationProfile(
        fullName: String,
        phoneNumber: String,
        phoneVerified: Boolean,
        email: String,
        defaultAddress: String,
        role: UserRole,
        isExistingProfile: Boolean,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveUserProfile(
                fullName = fullName,
                phoneNumber = phoneNumber,
                phoneVerified = phoneVerified,
                email = email,
                defaultAddress = defaultAddress,
                role = role,
                isExistingProfile = isExistingProfile
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _bookingDraft.update { draft ->
                        if (draft.address.isBlank()) draft.copy(address = defaultAddress.trim()) else draft
                    }
                    _showProfileEditor.value = false
                    _snackbarMessage.value = "Account verified & saved successfully"
                    onSaved()
                },
                onFailure = { error ->
                    _snackbarMessage.value = error.localizedMessage ?: "Failed to save profile"
                }
            )
        }
    }

    fun submitBooking(
        customerName: String,
        customerPhone: String,
        onConfirmed: (CleaningBooking) -> Unit
    ) {
        val draft = _bookingDraft.value
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createBooking(
                service = draft.service,
                customerName = customerName,
                customerPhone = customerPhone,
                scheduledDate = draft.selectedDate,
                scheduledTime = draft.selectedTime,
                address = draft.address,
                notes = draft.notes
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { created ->
                    _confirmedBooking.value = created
                    _bookingDraft.update { it.copy(notes = "") }
                    onConfirmed(created)
                },
                onFailure = { error ->
                    _snackbarMessage.value = error.localizedMessage ?: "Could not confirm booking"
                }
            )
        }
    }

    fun cancelBooking(bookingId: String) {
        runMutation("Booking cancelled") {
            repository.cancelBooking(bookingId)
        }
    }

    fun acceptOrderAsPartner(bookingId: String, partnerName: String) {
        runMutation("Order accepted — ready to start") {
            repository.acceptBookingAsPartner(bookingId, partnerName)
        }
    }

    fun startOrderAsPartner(bookingId: String) {
        runMutation("Service marked In Progress") {
            repository.startBookingAsPartner(bookingId)
        }
    }

    fun completeOrderAsPartner(bookingId: String) {
        runMutation("Service completed! Customer can now pay.") {
            repository.completeBookingAsPartner(bookingId)
        }
    }

    fun payAfterCompletion(bookingId: String, method: PaymentMethod) {
        runMutation("Payment completed via ${method.label}") {
            repository.payForCompletedBooking(bookingId, method)
        }
    }

    fun adminUpdateBooking(
        bookingId: String,
        status: BookingStatus,
        partnerName: String?,
        paymentStatus: PaymentStatus?
    ) {
        runMutation("Booking updated by Admin") {
            repository.adminUpdateBooking(bookingId, status, partnerName, paymentStatus)
        }
    }

    fun adminUpdateUser(
        targetUserId: String,
        role: UserRole,
        defaultAddress: String
    ) {
        runMutation("Customer record updated by Admin") {
            repository.adminUpdateUser(targetUserId, role, defaultAddress)
        }
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarMessage.value = successMessage },
                onFailure = { error ->
                    _snackbarMessage.value = error.localizedMessage ?: "Operation failed"
                }
            )
        }
    }

    private fun <T> Flow<T>.toUiState(fallbackMessage: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackMessage, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "GaliloVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
