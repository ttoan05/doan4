package com.example.homeservice.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.homeservice.data.model.AdminDashboardStats
import com.example.homeservice.data.model.AdminLog
import com.example.homeservice.data.model.Booking
import com.example.homeservice.data.model.BookingStatusHistory
import com.example.homeservice.data.model.Category
import com.example.homeservice.data.model.Complaint
import com.example.homeservice.data.model.Promotion
import com.example.homeservice.data.model.ProviderVerificationItem
import com.example.homeservice.data.model.Report
import com.example.homeservice.data.model.Review
import com.example.homeservice.data.model.ServiceItem
import com.example.homeservice.data.model.User
import com.example.homeservice.data.repository.AdminRepository
import com.example.homeservice.utils.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: AdminRepository = AdminRepository()
) : ViewModel() {

    private val _dashboardState = MutableStateFlow<UiState<AdminDashboardStats>>(UiState.Idle)
    val dashboardState: StateFlow<UiState<AdminDashboardStats>> = _dashboardState.asStateFlow()

    private val _usersState = MutableStateFlow<UiState<List<User>>>(UiState.Idle)
    val usersState: StateFlow<UiState<List<User>>> = _usersState.asStateFlow()

    private val _providersState = MutableStateFlow<UiState<List<ProviderVerificationItem>>>(UiState.Idle)
    val providersState: StateFlow<UiState<List<ProviderVerificationItem>>> = _providersState.asStateFlow()

    private val _categoriesState = MutableStateFlow<UiState<List<Category>>>(UiState.Idle)
    val categoriesState: StateFlow<UiState<List<Category>>> = _categoriesState.asStateFlow()

    private val _servicesState = MutableStateFlow<UiState<List<ServiceItem>>>(UiState.Idle)
    val servicesState: StateFlow<UiState<List<ServiceItem>>> = _servicesState.asStateFlow()

    private val _bookingsState = MutableStateFlow<UiState<List<Booking>>>(UiState.Idle)
    val bookingsState: StateFlow<UiState<List<Booking>>> = _bookingsState.asStateFlow()

    private val _bookingHistoryState = MutableStateFlow<UiState<List<BookingStatusHistory>>>(UiState.Idle)
    val bookingHistoryState: StateFlow<UiState<List<BookingStatusHistory>>> = _bookingHistoryState.asStateFlow()

    private val _promotionsState = MutableStateFlow<UiState<List<Promotion>>>(UiState.Idle)
    val promotionsState: StateFlow<UiState<List<Promotion>>> = _promotionsState.asStateFlow()

    private val _complaintsState = MutableStateFlow<UiState<List<Complaint>>>(UiState.Idle)
    val complaintsState: StateFlow<UiState<List<Complaint>>> = _complaintsState.asStateFlow()

    private val _reportsState = MutableStateFlow<UiState<List<Report>>>(UiState.Idle)
    val reportsState: StateFlow<UiState<List<Report>>> = _reportsState.asStateFlow()

    private val _reviewsState = MutableStateFlow<UiState<List<Review>>>(UiState.Idle)
    val reviewsState: StateFlow<UiState<List<Review>>> = _reviewsState.asStateFlow()

    private val _logsState = MutableStateFlow<UiState<List<AdminLog>>>(UiState.Idle)
    val logsState: StateFlow<UiState<List<AdminLog>>> = _logsState.asStateFlow()

    private val _actionMessage = MutableStateFlow<Pair<Boolean, String>?>(null)
    val actionMessage: StateFlow<Pair<Boolean, String>?> = _actionMessage.asStateFlow()

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun currentUid(): String? = repository.currentUid()

    fun loadDashboardStats() {
        _dashboardState.value = UiState.Loading
        viewModelScope.launch {
            repository.getDashboardStats()
                .onSuccess { _dashboardState.value = UiState.Success(it) }
                .onFailure { _dashboardState.value = UiState.Error(it.message ?: "Lỗi tải thống kê.") }
        }
    }

    fun loadUsers(roleFilter: String? = null) {
        _usersState.value = UiState.Loading
        viewModelScope.launch {
            repository.getUsers(roleFilter)
                .onSuccess { list ->
                    _usersState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _usersState.value = UiState.Error(it.message ?: "Lỗi tải người dùng.") }
        }
    }

    fun setUserAccountStatus(targetUid: String, newStatus: String, reason: String, roleFilter: String? = null) {
        viewModelScope.launch {
            repository.setUserAccountStatus(targetUid, newStatus, reason)
                .onSuccess {
                    _actionMessage.value = true to "Đã cập nhật trạng thái tài khoản."
                    loadUsers(roleFilter)
                    loadDashboardStats()
                }
                .onFailure {
                    _actionMessage.value = false to (it.message ?: "Thao tác thất bại.")
                }
        }
    }

    fun loadProviderVerifications(statusFilter: String? = null) {
        _providersState.value = UiState.Loading
        viewModelScope.launch {
            repository.getProviderVerifications(statusFilter)
                .onSuccess { list ->
                    _providersState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _providersState.value = UiState.Error(it.message ?: "Lỗi tải hồ sơ thợ.") }
        }
    }

    fun reviewProvider(providerId: String, decision: String, adminNote: String, statusFilter: String? = null) {
        viewModelScope.launch {
            repository.reviewProviderVerification(providerId, decision, adminNote)
                .onSuccess {
                    _actionMessage.value = true to "Đã cập nhật kết quả duyệt hồ sơ."
                    loadProviderVerifications(statusFilter)
                    loadDashboardStats()
                }
                .onFailure {
                    _actionMessage.value = false to (it.message ?: "Không thể cập nhật.")
                }
        }
    }

    fun loadCategories() {
        _categoriesState.value = UiState.Loading
        viewModelScope.launch {
            repository.getAllCategories()
                .onSuccess { list ->
                    _categoriesState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _categoriesState.value = UiState.Error(it.message ?: "Lỗi tải danh mục.") }
        }
    }

    fun saveCategory(category: Category) {
        viewModelScope.launch {
            repository.saveCategory(category)
                .onSuccess {
                    _actionMessage.value = true to "Đã lưu danh mục."
                    loadCategories()
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể lưu danh mục.") }
        }
    }

    fun toggleCategoryActive(category: Category, isActive: Boolean) {
        viewModelScope.launch {
            repository.toggleCategoryActive(category.id, category.name, isActive)
                .onSuccess {
                    _actionMessage.value = true to if (isActive) "Đã bật danh mục." else "Đã ẩn danh mục."
                    loadCategories()
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể cập nhật.") }
        }
    }

    suspend fun countServicesInCategory(categoryId: String): Result<Int> =
        repository.countServicesInCategory(categoryId)

    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            repository.deleteCategory(category.id, category.name)
                .onSuccess {
                    _actionMessage.value = true to "Đã xóa danh mục."
                    loadCategories()
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể xóa danh mục.") }
        }
    }

    fun loadServices(categoryId: String? = null) {
        _servicesState.value = UiState.Loading
        viewModelScope.launch {
            repository.getAllServices(categoryId)
                .onSuccess { list ->
                    _servicesState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _servicesState.value = UiState.Error(it.message ?: "Lỗi tải dịch vụ.") }
        }
    }

    fun saveService(service: ServiceItem, categoryFilter: String? = null) {
        viewModelScope.launch {
            repository.saveService(service)
                .onSuccess {
                    _actionMessage.value = true to "Đã lưu dịch vụ."
                    loadServices(categoryFilter)
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể lưu dịch vụ.") }
        }
    }

    fun toggleServiceActive(service: ServiceItem, isActive: Boolean, categoryFilter: String? = null) {
        viewModelScope.launch {
            repository.toggleServiceActive(service.id, service.name, isActive)
                .onSuccess {
                    _actionMessage.value = true to if (isActive) "Đã bật dịch vụ." else "Đã ẩn dịch vụ."
                    loadServices(categoryFilter)
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể cập nhật.") }
        }
    }

    fun deleteService(service: ServiceItem, categoryFilter: String? = null) {
        viewModelScope.launch {
            repository.deleteService(service.id, service.name)
                .onSuccess {
                    _actionMessage.value = true to "Đã xóa dịch vụ."
                    loadServices(categoryFilter)
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể xóa dịch vụ.") }
        }
    }

    fun seedSampleCatalog(categoryFilter: String? = null) {
        viewModelScope.launch {
            repository.seedSampleCatalog()
                .onSuccess { (addedCats, addedSvcs) ->
                    val message = if (addedCats == 0 && addedSvcs == 0) {
                        "Đã đồng bộ ảnh Cloudinary cho danh mục & dịch vụ hiện có!"
                    } else {
                        "Đã thêm $addedCats danh mục và $addedSvcs dịch vụ (kèm ảnh Cloudinary)!"
                    }
                    _actionMessage.value = true to message
                    loadCategories()
                    loadServices(categoryFilter)
                }
                .onFailure {
                    _actionMessage.value = false to (it.message ?: "Không thể thêm dữ liệu mẫu.")
                }
        }
    }

    fun loadBookings(statusFilter: String? = null) {
        _bookingsState.value = UiState.Loading
        viewModelScope.launch {
            repository.getAllBookings(statusFilter)
                .onSuccess { list ->
                    _bookingsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _bookingsState.value = UiState.Error(it.message ?: "Lỗi tải đơn đặt.") }
        }
    }

    fun loadBookingHistory(bookingId: String) {
        _bookingHistoryState.value = UiState.Loading
        viewModelScope.launch {
            repository.getBookingHistory(bookingId)
                .onSuccess { list ->
                    _bookingHistoryState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _bookingHistoryState.value = UiState.Error(it.message ?: "Lỗi tải lịch sử.") }
        }
    }

    fun adminCancelBooking(booking: Booking, reason: String, statusFilter: String? = null) {
        viewModelScope.launch {
            repository.adminCancelBooking(booking, reason)
                .onSuccess {
                    _actionMessage.value = true to "Đã hủy đơn đặt dịch vụ."
                    loadBookings(statusFilter)
                    loadDashboardStats()
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể hủy đơn.") }
        }
    }

    fun loadPromotions() {
        _promotionsState.value = UiState.Loading
        viewModelScope.launch {
            repository.getAllPromotions()
                .onSuccess { list ->
                    _promotionsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _promotionsState.value = UiState.Error(it.message ?: "Lỗi tải khuyến mãi.") }
        }
    }

    fun savePromotion(promotion: Promotion) {
        viewModelScope.launch {
            repository.savePromotion(promotion)
                .onSuccess {
                    _actionMessage.value = true to "Đã lưu mã khuyến mãi."
                    loadPromotions()
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể lưu khuyến mãi.") }
        }
    }

    fun togglePromotionActive(promotion: Promotion, isActive: Boolean) {
        viewModelScope.launch {
            repository.togglePromotionActive(promotion.id, promotion.code, isActive)
                .onSuccess {
                    _actionMessage.value = true to if (isActive) "Đã bật mã ${promotion.code}." else "Đã tắt mã ${promotion.code}."
                    loadPromotions()
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể cập nhật.") }
        }
    }

    fun deletePromotion(promotion: Promotion) {
        viewModelScope.launch {
            repository.deletePromotion(promotion.id, promotion.code)
                .onSuccess {
                    _actionMessage.value = true to "Đã xóa mã ${promotion.code}."
                    loadPromotions()
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể xóa.") }
        }
    }

    fun loadComplaints(statusFilter: String? = null) {
        _complaintsState.value = UiState.Loading
        viewModelScope.launch {
            repository.getComplaints(statusFilter)
                .onSuccess { list ->
                    _complaintsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _complaintsState.value = UiState.Error(it.message ?: "Lỗi tải khiếu nại.") }
        }
    }

    fun resolveComplaint(complaint: Complaint, status: String, resolution: String, statusFilter: String? = null) {
        viewModelScope.launch {
            repository.resolveComplaint(complaint, status, resolution)
                .onSuccess {
                    _actionMessage.value = true to "Đã cập nhật khiếu nại."
                    loadComplaints(statusFilter)
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể xử lý.") }
        }
    }

    fun loadReports(statusFilter: String? = null) {
        _reportsState.value = UiState.Loading
        viewModelScope.launch {
            repository.getReports(statusFilter)
                .onSuccess { list ->
                    _reportsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _reportsState.value = UiState.Error(it.message ?: "Lỗi tải báo cáo.") }
        }
    }

    fun resolveReport(report: Report, status: String, adminNote: String, statusFilter: String? = null) {
        viewModelScope.launch {
            repository.resolveReport(report, status, adminNote)
                .onSuccess {
                    _actionMessage.value = true to "Đã cập nhật báo cáo."
                    loadReports(statusFilter)
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể xử lý.") }
        }
    }

    fun loadReviews() {
        _reviewsState.value = UiState.Loading
        viewModelScope.launch {
            repository.getAllReviews()
                .onSuccess { list ->
                    _reviewsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _reviewsState.value = UiState.Error(it.message ?: "Lỗi tải đánh giá.") }
        }
    }

    fun deleteReview(review: Review) {
        viewModelScope.launch {
            repository.deleteReview(review)
                .onSuccess {
                    _actionMessage.value = true to "Đã xóa đánh giá."
                    loadReviews()
                }
                .onFailure { _actionMessage.value = false to (it.message ?: "Không thể xóa đánh giá.") }
        }
    }

    fun loadAdminLogs() {
        _logsState.value = UiState.Loading
        viewModelScope.launch {
            repository.getAdminLogs()
                .onSuccess { list ->
                    _logsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _logsState.value = UiState.Error(it.message ?: "Lỗi tải nhật ký.") }
        }
    }
}
