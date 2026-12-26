package com.example.homeservice.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.homeservice.data.model.Address
import com.example.homeservice.data.model.Category
import com.example.homeservice.data.model.NotificationItem
import com.example.homeservice.data.model.Promotion
import com.example.homeservice.data.model.ProviderPublicInfo
import com.example.homeservice.data.model.Review
import com.example.homeservice.data.model.ServiceItem
import com.example.homeservice.data.model.User
import com.example.homeservice.data.model.VoucherOverview
import com.example.homeservice.data.repository.CustomerRepository
import com.example.homeservice.utils.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CustomerViewModel(
    private val repository: CustomerRepository = CustomerRepository()
) : ViewModel() {

    private val _userState = MutableStateFlow<UiState<User>>(UiState.Idle)
    val userState: StateFlow<UiState<User>> = _userState.asStateFlow()

    private val _profileActionState = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val profileActionState: StateFlow<UiState<Unit>> = _profileActionState.asStateFlow()

    private val _categoriesState = MutableStateFlow<UiState<List<Category>>>(UiState.Idle)
    val categoriesState: StateFlow<UiState<List<Category>>> = _categoriesState.asStateFlow()

    private val _servicesState = MutableStateFlow<UiState<List<ServiceItem>>>(UiState.Idle)
    val servicesState: StateFlow<UiState<List<ServiceItem>>> = _servicesState.asStateFlow()

    private val _serviceDetailState = MutableStateFlow<UiState<ServiceItem>>(UiState.Idle)
    val serviceDetailState: StateFlow<UiState<ServiceItem>> = _serviceDetailState.asStateFlow()

    private val _providersState = MutableStateFlow<UiState<List<ProviderPublicInfo>>>(UiState.Idle)
    val providersState: StateFlow<UiState<List<ProviderPublicInfo>>> = _providersState.asStateFlow()

    private val _providerDetailState = MutableStateFlow<UiState<ProviderPublicInfo>>(UiState.Idle)
    val providerDetailState: StateFlow<UiState<ProviderPublicInfo>> = _providerDetailState.asStateFlow()

    private val _reviewsState = MutableStateFlow<UiState<List<Review>>>(UiState.Idle)
    val reviewsState: StateFlow<UiState<List<Review>>> = _reviewsState.asStateFlow()

    private val _addressesState = MutableStateFlow<UiState<List<Address>>>(UiState.Idle)
    val addressesState: StateFlow<UiState<List<Address>>> = _addressesState.asStateFlow()

    private val _addressActionState = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val addressActionState: StateFlow<UiState<Unit>> = _addressActionState.asStateFlow()

    private val _notificationsState = MutableStateFlow<UiState<List<NotificationItem>>>(UiState.Idle)
    val notificationsState: StateFlow<UiState<List<NotificationItem>>> = _notificationsState.asStateFlow()

    private val _promotionsState = MutableStateFlow<UiState<List<Promotion>>>(UiState.Idle)
    val promotionsState: StateFlow<UiState<List<Promotion>>> = _promotionsState.asStateFlow()

    private val _voucherOverviewState = MutableStateFlow<UiState<VoucherOverview>>(UiState.Idle)
    val voucherOverviewState: StateFlow<UiState<VoucherOverview>> = _voucherOverviewState.asStateFlow()

    private val _promoActionState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val promoActionState: StateFlow<UiState<String>> = _promoActionState.asStateFlow()

    private val _favoritesState = MutableStateFlow<UiState<List<ServiceItem>>>(UiState.Idle)
    val favoritesState: StateFlow<UiState<List<ServiceItem>>> = _favoritesState.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    fun loadCurrentUser() {
        viewModelScope.launch {
            _userState.value = UiState.Loading
            repository.getCurrentUser()
                .onSuccess { _userState.value = UiState.Success(it) }
                .onFailure { _userState.value = UiState.Error(it.message ?: "Lỗi tải hồ sơ.") }
        }
    }

    fun updateProfile(fullName: String, phone: String) {
        viewModelScope.launch {
            _profileActionState.value = UiState.Loading
            repository.updateProfile(fullName, phone)
                .onSuccess {
                    _profileActionState.value = UiState.Success(Unit)
                    loadCurrentUser()
                }
                .onFailure { _profileActionState.value = UiState.Error(it.message ?: "Lỗi cập nhật hồ sơ.") }
        }
    }

    fun updateAvatar(avatarUrl: String) {
        viewModelScope.launch {
            _profileActionState.value = UiState.Loading
            repository.updateAvatar(avatarUrl)
                .onSuccess {
                    _profileActionState.value = UiState.Success(Unit)
                    loadCurrentUser()
                }
                .onFailure { _profileActionState.value = UiState.Error(it.message ?: "Lỗi lưu ảnh đại diện.") }
        }
    }

    fun resetProfileActionState() {
        _profileActionState.value = UiState.Idle
    }

    fun loadCategories() {
        viewModelScope.launch {
            _categoriesState.value = UiState.Loading
            repository.getCategories()
                .onSuccess { list ->
                    _categoriesState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _categoriesState.value = UiState.Error(it.message ?: "Lỗi tải danh mục.") }
        }
    }

    fun loadServices(categoryId: String? = null) {
        viewModelScope.launch {
            _servicesState.value = UiState.Loading
            repository.getServices(categoryId)
                .onSuccess { list ->
                    _servicesState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _servicesState.value = UiState.Error(it.message ?: "Lỗi tải dịch vụ.") }
        }
    }

    fun loadServiceDetail(serviceId: String) {
        viewModelScope.launch {
            _serviceDetailState.value = UiState.Loading
            repository.getServiceById(serviceId)
                .onSuccess { _serviceDetailState.value = UiState.Success(it) }
                .onFailure { _serviceDetailState.value = UiState.Error(it.message ?: "Lỗi tải dịch vụ.") }
        }
    }

    fun loadProvidersForService(serviceId: String) {
        viewModelScope.launch {
            _providersState.value = UiState.Loading
            repository.getApprovedProvidersForService(serviceId)
                .onSuccess { list ->
                    _providersState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _providersState.value = UiState.Error(it.message ?: "Lỗi tải danh sách thợ.") }
        }
    }

    fun loadProviderPublicProfile(providerId: String) {
        viewModelScope.launch {
            _providerDetailState.value = UiState.Loading
            repository.getProviderPublicProfile(providerId)
                .onSuccess { _providerDetailState.value = UiState.Success(it) }
                .onFailure { _providerDetailState.value = UiState.Error(it.message ?: "Lỗi tải hồ sơ thợ.") }
        }
    }

    fun loadProviderReviews(providerId: String) {
        viewModelScope.launch {
            _reviewsState.value = UiState.Loading
            repository.getProviderReviews(providerId)
                .onSuccess { list ->
                    _reviewsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _reviewsState.value = UiState.Error(it.message ?: "Lỗi tải đánh giá.") }
        }
    }

    fun loadAddresses() {
        viewModelScope.launch {
            _addressesState.value = UiState.Loading
            repository.getAddresses()
                .onSuccess { list ->
                    _addressesState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _addressesState.value = UiState.Error(it.message ?: "Lỗi tải địa chỉ.") }
        }
    }

    fun saveAddress(address: Address) {
        viewModelScope.launch {
            _addressActionState.value = UiState.Loading
            repository.saveAddress(address)
                .onSuccess {
                    _addressActionState.value = UiState.Success(Unit)
                    loadAddresses()
                }
                .onFailure { _addressActionState.value = UiState.Error(it.message ?: "Lỗi lưu địa chỉ.") }
        }
    }

    fun deleteAddress(addressId: String) {
        viewModelScope.launch {
            _addressActionState.value = UiState.Loading
            repository.deleteAddress(addressId)
                .onSuccess {
                    _addressActionState.value = UiState.Success(Unit)
                    loadAddresses()
                }
                .onFailure { _addressActionState.value = UiState.Error(it.message ?: "Lỗi xóa địa chỉ.") }
        }
    }

    fun resetAddressActionState() {
        _addressActionState.value = UiState.Idle
    }

    fun loadNotifications() {
        viewModelScope.launch {
            _notificationsState.value = UiState.Loading
            repository.getNotifications()
                .onSuccess { list ->
                    _notificationsState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _notificationsState.value = UiState.Error(it.message ?: "Lỗi tải thông báo.") }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
            loadNotifications()
        }
    }

    fun loadPromotions() {
        viewModelScope.launch {
            _promotionsState.value = UiState.Loading
            repository.getVoucherOverview()
                .onSuccess { overview ->
                    _voucherOverviewState.value = UiState.Success(overview)
                    _promotionsState.value = if (overview.availablePromotions.isEmpty()) {
                        UiState.Empty
                    } else {
                        UiState.Success(overview.availablePromotions)
                    }
                }
                .onFailure {
                    _promotionsState.value = UiState.Empty
                }
        }
    }

    fun loadVoucherOverview() {
        viewModelScope.launch {
            _voucherOverviewState.value = UiState.Loading
            repository.getVoucherOverview()
                .onSuccess { overview ->
                    _voucherOverviewState.value = UiState.Success(overview)
                    _promotionsState.value = if (overview.availablePromotions.isEmpty()) {
                        UiState.Empty
                    } else {
                        UiState.Success(overview.availablePromotions)
                    }
                }
                .onFailure {
                    _voucherOverviewState.value = UiState.Error(it.message ?: "Lỗi tải danh sách ưu đãi.")
                }
        }
    }

    fun savePromoCode(code: String) {
        viewModelScope.launch {
            _promoActionState.value = UiState.Loading
            repository.savePromotion(code)
                .onSuccess {
                    _promoActionState.value = UiState.Success("Đã lưu mã ${code.trim().uppercase()} vào Voucher của tôi!")
                    loadVoucherOverview()
                }
                .onFailure {
                    _promoActionState.value = UiState.Error(it.message ?: "Không thể lưu mã ưu đãi.")
                }
        }
    }

    fun resetPromoActionState() {
        _promoActionState.value = UiState.Idle
    }

    fun loadFavorites() {
        viewModelScope.launch {
            _favoritesState.value = UiState.Loading
            repository.getFavoriteServices()
                .onSuccess { list ->
                    _favoritesState.value = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
                }
                .onFailure { _favoritesState.value = UiState.Error(it.message ?: "Lỗi tải yêu thích.") }
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead()
            loadNotifications()
            refreshUnreadCount()
        }
    }

    fun refreshUnreadCount() {
        viewModelScope.launch {
            _unreadCount.value = repository.getUnreadNotificationCount()
        }
    }
}
