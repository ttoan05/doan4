package com.example.homeservice.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.homeservice.data.model.AddressSnapshot
import com.example.homeservice.data.model.Booking
import com.example.homeservice.data.model.BookingStatusHistory
import com.example.homeservice.data.repository.BookingRepository
import com.example.homeservice.utils.UiState
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BookingViewModel(
    private val repository: BookingRepository = BookingRepository()
) : ViewModel() {

    private val _bookingsState = MutableStateFlow<UiState<List<Booking>>>(UiState.Idle)
    val bookingsState: StateFlow<UiState<List<Booking>>> = _bookingsState.asStateFlow()

    private val _bookingDetailState = MutableStateFlow<UiState<Booking>>(UiState.Idle)
    val bookingDetailState: StateFlow<UiState<Booking>> = _bookingDetailState.asStateFlow()

    private val _historyState = MutableStateFlow<UiState<List<BookingStatusHistory>>>(UiState.Idle)
    val historyState: StateFlow<UiState<List<BookingStatusHistory>>> = _historyState.asStateFlow()

    private val _createBookingState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val createBookingState: StateFlow<UiState<String>> = _createBookingState.asStateFlow()

    private val _actionState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val actionState: StateFlow<UiState<String>> = _actionState.asStateFlow()

    fun loadCustomerBookings() {
        viewModelScope.launch {
            _bookingsState.value = UiState.Loading
            repository.getCustomerBookings()
                .onSuccess { list ->
                    _bookingsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _bookingsState.value = UiState.Error(it.message ?: "Lỗi tải đơn đặt.") }
        }
    }

    fun observeBookingDetail(bookingId: String) {
        viewModelScope.launch {
            _bookingDetailState.value = UiState.Loading
            repository.observeBooking(bookingId).collect { result ->
                result.onSuccess {
                    _bookingDetailState.value = UiState.Success(it)
                    loadBookingHistory(bookingId)
                }.onFailure {
                    _bookingDetailState.value = UiState.Error(it.message ?: "Lỗi tải chi tiết đơn.")
                }
            }
        }
    }

    fun loadBookingHistory(bookingId: String) {
        viewModelScope.launch {
            _historyState.value = UiState.Loading
            repository.getBookingHistory(bookingId)
                .onSuccess { list ->
                    _historyState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _historyState.value = UiState.Error(it.message ?: "Lỗi tải lịch sử.") }
        }
    }

    fun createBooking(
        serviceId: String,
        serviceName: String,
        categoryId: String,
        categoryName: String,
        referencePrice: Double,
        addressSnapshot: AddressSnapshot,
        scheduledAt: Timestamp,
        note: String,
        preferredProviderId: String? = null,
        promoCode: String = "",
        discountAmount: Double = 0.0
    ) {
        viewModelScope.launch {
            _createBookingState.value = UiState.Loading
            repository.createBooking(
                serviceId = serviceId,
                serviceName = serviceName,
                categoryId = categoryId,
                categoryName = categoryName,
                referencePrice = referencePrice,
                addressSnapshot = addressSnapshot,
                scheduledAt = scheduledAt,
                note = note,
                preferredProviderId = preferredProviderId,
                promoCode = promoCode,
                discountAmount = discountAmount
            ).onSuccess { bookingId ->
                _createBookingState.value = UiState.Success(bookingId)
            }.onFailure {
                _createBookingState.value = UiState.Error(it.message ?: "Tạo đơn thất bại.")
            }
        }
    }

    fun cancelBooking(bookingId: String, reason: String) {
        viewModelScope.launch {
            _actionState.value = UiState.Loading
            repository.cancelBooking(bookingId, reason)
                .onSuccess { _actionState.value = UiState.Success("Đã hủy đơn đặt dịch vụ.") }
                .onFailure { _actionState.value = UiState.Error(it.message ?: "Hủy đơn thất bại.") }
        }
    }

    fun confirmCompleted(bookingId: String) {
        viewModelScope.launch {
            _actionState.value = UiState.Loading
            repository.confirmCompleted(bookingId)
                .onSuccess { _actionState.value = UiState.Success("Đã xác nhận hoàn thành công việc.") }
                .onFailure { _actionState.value = UiState.Error(it.message ?: "Xác nhận thất bại.") }
        }
    }

    fun submitReview(booking: Booking, rating: Int, comment: String) {
        viewModelScope.launch {
            _actionState.value = UiState.Loading
            repository.submitReview(booking, rating, comment)
                .onSuccess { _actionState.value = UiState.Success("Cảm ơn bạn đã gửi đánh giá!") }
                .onFailure { _actionState.value = UiState.Error(it.message ?: "Gửi đánh giá thất bại.") }
        }
    }

    fun resetActionState() {
        _actionState.value = UiState.Idle
    }
}
