package com.example.homeservice.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.homeservice.data.model.Booking
import com.example.homeservice.data.model.ProviderProfile
import com.example.homeservice.data.model.Review
import com.example.homeservice.data.model.ServiceItem
import com.example.homeservice.data.model.User
import com.example.homeservice.data.repository.ProviderDashboardData
import com.example.homeservice.data.repository.ProviderRepository
import com.example.homeservice.utils.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProviderViewModel(
    private val repository: ProviderRepository = ProviderRepository()
) : ViewModel() {

    private val _dashboardState = MutableStateFlow<UiState<ProviderDashboardData>>(UiState.Idle)
    val dashboardState: StateFlow<UiState<ProviderDashboardData>> = _dashboardState.asStateFlow()

    private val _availableJobsState = MutableStateFlow<UiState<List<Booking>>>(UiState.Idle)
    val availableJobsState: StateFlow<UiState<List<Booking>>> = _availableJobsState.asStateFlow()

    private val _myBookingsState = MutableStateFlow<UiState<List<Booking>>>(UiState.Idle)
    val myBookingsState: StateFlow<UiState<List<Booking>>> = _myBookingsState.asStateFlow()

    private val _reviewsState = MutableStateFlow<UiState<List<Review>>>(UiState.Idle)
    val reviewsState: StateFlow<UiState<List<Review>>> = _reviewsState.asStateFlow()

    private val _profileState = MutableStateFlow<UiState<Pair<User, ProviderProfile>>>(UiState.Idle)
    val profileState: StateFlow<UiState<Pair<User, ProviderProfile>>> = _profileState.asStateFlow()

    private val _servicesState = MutableStateFlow<UiState<List<ServiceItem>>>(UiState.Idle)
    val servicesState: StateFlow<UiState<List<ServiceItem>>> = _servicesState.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    private val _actionMessage = MutableStateFlow<Pair<Boolean, String>?>(null)
    val actionMessage: StateFlow<Pair<Boolean, String>?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun currentUid(): String? = repository.currentUid()

    fun loadDashboard() {
        viewModelScope.launch {
            _dashboardState.value = UiState.Loading
            repository.getDashboardData()
                .onSuccess { _dashboardState.value = UiState.Success(it) }
                .onFailure { _dashboardState.value = UiState.Error(it.message ?: "Lỗi tải tổng quan.") }
        }
    }

    fun loadAvailableJobs() {
        viewModelScope.launch {
            _availableJobsState.value = UiState.Loading
            val serviceIds = repository.getProviderProfile().getOrNull()?.serviceIds ?: emptyList()
            repository.getAvailableJobs(serviceIds)
                .onSuccess { list ->
                    _availableJobsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure {
                    _availableJobsState.value = UiState.Error(it.message ?: "Lỗi tải danh sách việc.")
                }
        }
    }

    fun loadMyBookings() {
        viewModelScope.launch {
            _myBookingsState.value = UiState.Loading
            repository.getMyBookings()
                .onSuccess { list ->
                    _myBookingsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure {
                    _myBookingsState.value = UiState.Error(it.message ?: "Lỗi tải lịch việc.")
                }
        }
    }

    fun loadProfileAndServices() {
        viewModelScope.launch {
            _profileState.value = UiState.Loading
            val userRes = repository.getCurrentUser()
            val profileRes = repository.getProviderProfile()
            if (userRes.isSuccess && profileRes.isSuccess) {
                _profileState.value = UiState.Success(userRes.getOrThrow() to profileRes.getOrThrow())
            } else {
                val msg = userRes.exceptionOrNull()?.message
                    ?: profileRes.exceptionOrNull()?.message
                    ?: "Không thể tải hồ sơ."
                _profileState.value = UiState.Error(msg)
            }

            repository.getAllActiveServices()
                .onSuccess { list ->
                    _servicesState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure {
                    _servicesState.value = UiState.Error(it.message ?: "Lỗi tải dịch vụ.")
                }
        }
    }

    fun loadReviews() {
        viewModelScope.launch {
            _reviewsState.value = UiState.Loading
            repository.getProviderReviews()
                .onSuccess { list ->
                    _reviewsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure {
                    _reviewsState.value = UiState.Error(it.message ?: "Lỗi tải đánh giá.")
                }
        }
    }

    fun toggleAvailability(isAvailable: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.toggleAvailability(isAvailable)
                .onSuccess { status ->
                    val label = if (status) "Đã bật trạng thái Sẵn sàng nhận việc" else "Đã chuyển sang Tạm nghỉ"
                    _actionMessage.value = true to label
                    loadDashboard()
                    val current = _profileState.value
                    if (current is UiState.Success) {
                        _profileState.value = UiState.Success(
                            current.data.first to current.data.second.copy(isAvailable = status)
                        )
                    }
                }
                .onFailure {
                    _actionMessage.value = false to (it.message ?: "Không thể cập nhật trạng thái.")
                }
            _isBusy.value = false
        }
    }

    fun updateProfile(
        fullName: String,
        phone: String,
        bio: String,
        skills: List<String>,
        serviceIds: List<String>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfile(fullName, phone, bio, skills, serviceIds)
                .onSuccess {
                    _actionMessage.value = true to "Đã lưu hồ sơ chuyên môn!"
                    loadProfileAndServices()
                }
                .onFailure {
                    _actionMessage.value = false to (it.message ?: "Không thể cập nhật hồ sơ.")
                }
            _isBusy.value = false
        }
    }

    fun updateAvatar(avatarUrl: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateAvatar(avatarUrl)
                .onSuccess {
                    _actionMessage.value = true to "Đã cập nhật ảnh đại diện!"
                    loadProfileAndServices()
                    loadDashboard()
                }
                .onFailure {
                    _actionMessage.value = false to (it.message ?: "Không thể lưu ảnh đại diện.")
                }
            _isBusy.value = false
        }
    }

    fun acceptBooking(bookingId: String, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.acceptBooking(bookingId)
                .onSuccess {
                    _actionMessage.value = true to "Đã nhận đơn thành công!"
                    loadAvailableJobs()
                    loadDashboard()
                    loadMyBookings()
                    onDone?.invoke()
                }
                .onFailure {
                    _actionMessage.value = false to (it.message ?: "Không thể nhận đơn.")
                }
            _isBusy.value = false
        }
    }

    fun rejectBooking(bookingId: String, reason: String, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.rejectBooking(bookingId, reason)
                .onSuccess {
                    _actionMessage.value = true to "Đã từ chối yêu cầu."
                    loadAvailableJobs()
                    loadDashboard()
                    onDone?.invoke()
                }
                .onFailure {
                    _actionMessage.value = false to (it.message ?: "Không thể từ chối đơn.")
                }
            _isBusy.value = false
        }
    }

    fun startBooking(bookingId: String, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.startBooking(bookingId)
                .onSuccess {
                    _actionMessage.value = true to "Đã bắt đầu thực hiện công việc!"
                    loadMyBookings()
                    loadDashboard()
                    onDone?.invoke()
                }
                .onFailure {
                    _actionMessage.value = false to (it.message ?: "Không thể bắt đầu công việc.")
                }
            _isBusy.value = false
        }
    }

    fun requestCompletion(bookingId: String, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.requestCompletion(bookingId)
                .onSuccess {
                    _actionMessage.value = true to "Đã gửi yêu cầu xác nhận hoàn thành cho khách."
                    loadMyBookings()
                    loadDashboard()
                    onDone?.invoke()
                }
                .onFailure {
                    _actionMessage.value = false to (it.message ?: "Không thể báo hoàn thành.")
                }
            _isBusy.value = false
        }
    }

    fun refreshUnreadCount() {
        viewModelScope.launch {
            _unreadCount.value = repository.getUnreadNotificationCount()
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }
}
