package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BloodGroup
import com.example.data.Donor
import com.example.data.DonorFormInput
import com.example.data.DonorRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DonorSummary(
    val totalDonors: Int = 0,
    val availableDonors: Int = 0,
    val universalDonors: Int = 0
)

data class DonorFilterState(
    val searchQuery: String = "",
    val selectedBloodGroup: BloodGroup? = null,
    val availableOnly: Boolean = false
)

data class DonorActionState(
    val isSaving: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false
)

class DonorViewModel(
    private val repository: DonorRepository,
    private val currentUserId: String,
    private val isAdmin: Boolean = false
) : ViewModel() {

    private val _filterState = MutableStateFlow(DonorFilterState())
    val filterState: StateFlow<DonorFilterState> = _filterState.asStateFlow()

    private val _actionState = MutableStateFlow(DonorActionState())
    val actionState: StateFlow<DonorActionState> = _actionState.asStateFlow()

    val donorsState: StateFlow<UiState<List<Donor>>> = repository.observeDonors(currentUserId, isAdmin)
        .map<List<Donor>, UiState<List<Donor>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing donors", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load donor records."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val summaryState: StateFlow<DonorSummary> = donorsState
        .map { state ->
            when (state) {
                is UiState.Success -> {
                    val list = state.data
                    DonorSummary(
                        totalDonors = list.size,
                        availableDonors = list.count { it.available },
                        universalDonors = list.count { it.bloodGroup == BloodGroup.O_NEG.label && it.available }
                    )
                }
                else -> DonorSummary()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DonorSummary()
        )

    val filteredDonorsState: StateFlow<UiState<List<Donor>>> = combine(
        donorsState,
        _filterState
    ) { state, filter ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> {
                val query = filter.searchQuery.trim().lowercase(Locale.getDefault())
                val filtered = state.data.filter { donor ->
                    val matchesGroup = filter.selectedBloodGroup == null ||
                        donor.bloodGroup == filter.selectedBloodGroup.label
                    val matchesAvailability = !filter.availableOnly || donor.available
                    val matchesQuery = query.isEmpty() ||
                        donor.fullName.lowercase(Locale.getDefault()).contains(query) ||
                        donor.phone.lowercase(Locale.getDefault()).contains(query) ||
                        (donor.alternatePhone?.lowercase(Locale.getDefault())?.contains(query) == true) ||
                        donor.city.lowercase(Locale.getDefault()).contains(query) ||
                        (donor.email?.lowercase(Locale.getDefault())?.contains(query) == true) ||
                        donor.bloodGroup.lowercase(Locale.getDefault()).contains(query)
                    matchesGroup && matchesAvailability && matchesQuery
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun selectBloodGroupFilter(group: BloodGroup?) {
        val current = _filterState.value.selectedBloodGroup
        _filterState.value = _filterState.value.copy(
            selectedBloodGroup = if (current == group) null else group
        )
    }

    fun toggleAvailableOnly() {
        _filterState.value = _filterState.value.copy(
            availableOnly = !_filterState.value.availableOnly
        )
    }

    fun clearFilters() {
        _filterState.value = DonorFilterState()
    }

    fun saveDonor(editingDonor: Donor?, input: DonorFormInput, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _actionState.value = DonorActionState(isSaving = true)
            val result = if (editingDonor == null) {
                repository.addDonor(input)
            } else {
                repository.updateDonor(
                    donorId = editingDonor.id,
                    ownerUserId = editingDonor.userId,
                    input = input
                )
            }
            result.fold(
                onSuccess = {
                    _actionState.value = DonorActionState(
                        isSaving = false,
                        message = if (editingDonor == null) "Donor registered in Firebase." else "Donor record updated."
                    )
                    onSuccess()
                },
                onFailure = { error ->
                    _actionState.value = DonorActionState(
                        isSaving = false,
                        message = error.localizedMessage ?: "Failed to save donor record.",
                        isError = true
                    )
                }
            )
        }
    }

    fun toggleAvailability(donor: Donor) {
        viewModelScope.launch {
            val next = !donor.available
            repository.toggleAvailability(donor.id, donor.userId, next).fold(
                onSuccess = {
                    _actionState.value = DonorActionState(
                        message = if (next) "${donor.fullName} marked available." else "${donor.fullName} set to cooldown."
                    )
                },
                onFailure = { error ->
                    _actionState.value = DonorActionState(
                        message = error.localizedMessage ?: "Unable to update availability.",
                        isError = true
                    )
                }
            )
        }
    }

    fun logDonationToday(donor: Donor) {
        viewModelScope.launch {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            repository.logDonationToday(donor.id, donor.userId, today).fold(
                onSuccess = {
                    _actionState.value = DonorActionState(
                        message = "Logged donation for ${donor.fullName} ($today)."
                    )
                },
                onFailure = { error ->
                    _actionState.value = DonorActionState(
                        message = error.localizedMessage ?: "Failed to log donation.",
                        isError = true
                    )
                }
            )
        }
    }

    fun deleteDonor(donor: Donor, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _actionState.value = DonorActionState(isSaving = true)
            repository.deleteDonor(donor.id, donor.userId).fold(
                onSuccess = {
                    _actionState.value = DonorActionState(
                        isSaving = false,
                        message = "${donor.fullName} removed from registry."
                    )
                    onDeleted()
                },
                onFailure = { error ->
                    _actionState.value = DonorActionState(
                        isSaving = false,
                        message = error.localizedMessage ?: "Failed to delete donor record.",
                        isError = true
                    )
                }
            )
        }
    }

    fun clearActionMessage() {
        _actionState.value = _actionState.value.copy(message = null, isError = false)
    }

    private companion object {
        const val TAG = "DonorViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
