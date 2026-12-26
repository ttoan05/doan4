package com.example.homeservice.data.repository

import com.example.homeservice.data.model.Address
import com.example.homeservice.data.model.Category
import com.example.homeservice.data.model.Complaint
import com.example.homeservice.data.model.NotificationItem
import com.example.homeservice.data.model.Promotion
import com.example.homeservice.data.model.ProviderPublicInfo
import com.example.homeservice.data.model.ProviderProfile
import com.example.homeservice.data.model.Report
import com.example.homeservice.data.model.Review
import com.example.homeservice.data.model.ServiceItem
import com.example.homeservice.data.model.User
import com.example.homeservice.data.model.VoucherOverview
import com.example.homeservice.utils.Constants
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class CustomerRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun currentUid(): String? = auth.currentUser?.uid

    suspend fun getCurrentUser(): Result<User> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val doc = firestore.collection(Constants.COLLECTION_USERS).document(uid).get().await()
            val user = doc.toObject(User::class.java)
                ?: return Result.failure(Exception("Không tìm thấy hồ sơ người dùng."))
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải hồ sơ."))
        }
    }

    suspend fun updateProfile(fullName: String, phone: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            firestore.collection(Constants.COLLECTION_USERS).document(uid)
                .update(
                    mapOf(
                        "fullName" to fullName.trim(),
                        "phone" to phone.trim(),
                        "updatedAt" to Timestamp.now()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể cập nhật hồ sơ."))
        }
    }

    suspend fun updateAvatar(avatarUrl: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            firestore.collection(Constants.COLLECTION_USERS).document(uid)
                .update(
                    mapOf(
                        "avatarUrl" to avatarUrl.trim(),
                        "updatedAt" to Timestamp.now()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể lưu ảnh đại diện."))
        }
    }

    suspend fun getCategories(): Result<List<Category>> {
        return try {
            val snap = firestore.collection(Constants.COLLECTION_CATEGORIES)
                .limit(100)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                val isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                if (!isActive) return@mapNotNull null
                doc.toObject(Category::class.java)?.copy(id = doc.id, isActive = true)
            }.sortedBy { it.order }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải danh mục."))
        }
    }

    suspend fun getServices(categoryId: String? = null): Result<List<ServiceItem>> {
        return try {
            var query: com.google.firebase.firestore.Query =
                firestore.collection(Constants.COLLECTION_SERVICES)
            if (!categoryId.isNullOrBlank()) {
                query = query.whereEqualTo("categoryId", categoryId)
            }
            val snap = query.limit(200).get().await()
            val list = snap.documents.mapNotNull { doc ->
                val isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                if (!isActive) return@mapNotNull null
                val isFeatured = doc.getBoolean("isFeatured") ?: doc.getBoolean("featured") ?: false
                doc.toObject(ServiceItem::class.java)?.copy(
                    id = doc.id,
                    isActive = true,
                    isFeatured = isFeatured
                )
            }.sortedBy { it.name.lowercase() }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải dịch vụ."))
        }
    }

    suspend fun getServiceById(serviceId: String): Result<ServiceItem> {
        return try {
            val doc = firestore.collection(Constants.COLLECTION_SERVICES).document(serviceId).get().await()
            val isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
            val isFeatured = doc.getBoolean("isFeatured") ?: doc.getBoolean("featured") ?: false
            val item = doc.toObject(ServiceItem::class.java)?.copy(
                id = doc.id,
                isActive = isActive,
                isFeatured = isFeatured
            ) ?: return Result.failure(Exception("Dịch vụ không tồn tại."))
            Result.success(item)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải chi tiết dịch vụ."))
        }
    }

    suspend fun getApprovedProvidersForService(serviceId: String): Result<List<ProviderPublicInfo>> {
        return try {
            val snap = firestore.collection(Constants.COLLECTION_PROVIDER_PROFILES)
                .whereEqualTo("verificationStatus", Constants.VERIFICATION_APPROVED)
                .limit(50)
                .get()
                .await()

            val profiles = snap.documents.mapNotNull { doc ->
                val isAvail = doc.getBoolean("isAvailable") ?: doc.getBoolean("available") ?: false
                doc.toObject(ProviderProfile::class.java)?.copy(providerId = doc.id, isAvailable = isAvail)
            }.filter { profile ->
                profile.serviceIds.isEmpty() || profile.serviceIds.contains(serviceId)
            }

            val result = profiles.mapNotNull { profile ->
                val userDoc = firestore.collection(Constants.COLLECTION_USERS)
                    .document(profile.providerId).get().await()
                val user = userDoc.toObject(User::class.java)
                if (user != null && user.accountStatus == Constants.ACCOUNT_LOCKED) {
                    null
                } else {
                    ProviderPublicInfo(
                        providerId = profile.providerId,
                        fullName = user?.fullName?.ifBlank { "Thợ HomeService" } ?: "Thợ HomeService",
                        avatarUrl = user?.avatarUrl.orEmpty(),
                        bio = profile.bio,
                        skills = profile.skills,
                        serviceIds = profile.serviceIds,
                        servicePrices = profile.servicePrices,
                        isAvailable = profile.isAvailable,
                        ratingAvg = profile.ratingAvg,
                        ratingCount = profile.ratingCount
                    )
                }
            }.sortedWith(compareByDescending<ProviderPublicInfo> { it.isAvailable }.thenByDescending { it.ratingAvg })

            Result.success(result)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải danh sách thợ."))
        }
    }

    suspend fun getProviderPublicProfile(providerId: String): Result<ProviderPublicInfo> {
        return try {
            val pDoc = firestore.collection(Constants.COLLECTION_PROVIDER_PROFILES)
                .document(providerId).get().await()
            val isAvail = pDoc.getBoolean("isAvailable") ?: pDoc.getBoolean("available") ?: false
            val profile = pDoc.toObject(ProviderProfile::class.java)?.copy(isAvailable = isAvail)
                ?: return Result.failure(Exception("Không tìm thấy hồ sơ thợ."))
            val uDoc = firestore.collection(Constants.COLLECTION_USERS)
                .document(providerId).get().await()
            val user = uDoc.toObject(User::class.java)

            Result.success(
                ProviderPublicInfo(
                    providerId = providerId,
                    fullName = user?.fullName?.ifBlank { "Thợ HomeService" } ?: "Thợ HomeService",
                    avatarUrl = user?.avatarUrl.orEmpty(),
                    bio = profile.bio,
                    skills = profile.skills,
                    serviceIds = profile.serviceIds,
                    servicePrices = profile.servicePrices,
                    isAvailable = profile.isAvailable,
                    ratingAvg = profile.ratingAvg,
                    ratingCount = profile.ratingCount
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải hồ sơ thợ."))
        }
    }

    suspend fun getProviderReviews(providerId: String): Result<List<Review>> {
        return try {
            val snap = firestore.collection(Constants.COLLECTION_REVIEWS)
                .whereEqualTo("providerId", providerId)
                .limit(50)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(Review::class.java)?.copy(id = doc.id)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải đánh giá."))
        }
    }

    // --- Addresses ---
    suspend fun getAddresses(): Result<List<Address>> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val snap = firestore.collection(Constants.COLLECTION_ADDRESSES)
                .whereEqualTo("userId", uid)
                .limit(50)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                val isDef = doc.getBoolean("isDefault") ?: doc.getBoolean("default") ?: false
                doc.toObject(Address::class.java)?.copy(id = doc.id, isDefault = isDef)
            }.sortedWith(compareByDescending<Address> { it.isDefault }.thenByDescending { it.createdAt?.seconds ?: 0L })
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải địa chỉ."))
        }
    }

    suspend fun saveAddress(address: Address): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val now = Timestamp.now()
            val col = firestore.collection(Constants.COLLECTION_ADDRESSES)
            val docRef = if (address.id.isBlank()) col.document() else col.document(address.id)

            if (address.isDefault) {
                val existing = col.whereEqualTo("userId", uid).get().await()
                val batch = firestore.batch()
                existing.documents.forEach { d ->
                    val isDef = d.getBoolean("isDefault") ?: d.getBoolean("default") ?: false
                    if (d.id != docRef.id && isDef) {
                        batch.update(d.reference, "isDefault", false)
                    }
                }
                val data = address.copy(
                    id = docRef.id,
                    userId = uid,
                    createdAt = address.createdAt ?: now,
                    updatedAt = now
                )
                batch.set(docRef, data)
                batch.commit().await()
            } else {
                val data = address.copy(
                    id = docRef.id,
                    userId = uid,
                    createdAt = address.createdAt ?: now,
                    updatedAt = now
                )
                docRef.set(data).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể lưu địa chỉ."))
        }
    }

    suspend fun deleteAddress(addressId: String): Result<Unit> {
        return try {
            firestore.collection(Constants.COLLECTION_ADDRESSES).document(addressId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể xóa địa chỉ."))
        }
    }

    // --- Notifications ---
    suspend fun getNotifications(): Result<List<NotificationItem>> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val snap = firestore.collection(Constants.COLLECTION_NOTIFICATIONS)
                .whereEqualTo("recipientId", uid)
                .limit(50)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                val isRead = doc.getBoolean("isRead") ?: doc.getBoolean("read") ?: false
                doc.toObject(NotificationItem::class.java)?.copy(id = doc.id, isRead = isRead)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải thông báo."))
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        return try {
            firestore.collection(Constants.COLLECTION_NOTIFICATIONS)
                .document(notificationId)
                .update("isRead", true)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể cập nhật thông báo."))
        }
    }

    // --- Promotions & Vouchers ---
    suspend fun getActivePromotions(): Result<List<Promotion>> {
        return try {
            val snap = firestore.collection(Constants.COLLECTION_PROMOTIONS)
                .limit(50)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                val isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                if (!isActive) return@mapNotNull null
                doc.toObject(Promotion::class.java)?.copy(
                    id = doc.id,
                    code = doc.getString("code").orEmpty().trim().uppercase(),
                    isActive = true
                )
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải khuyến mãi."))
        }
    }

    private suspend fun getUsedPromoCodesInternal(uid: String, user: User): Set<String> {
        val used = user.usedPromoCodes
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        // Union with non-cancelled/non-rejected bookings so older orders are also enforced
        val bookingsSnap = firestore.collection(Constants.COLLECTION_BOOKINGS)
            .whereEqualTo("customerId", uid)
            .limit(200)
            .get()
            .await()
        bookingsSnap.documents.forEach { doc ->
            val status = doc.getString("status").orEmpty()
            val code = doc.getString("promoCode").orEmpty().trim().uppercase()
            if (code.isNotEmpty() &&
                status != Constants.BOOKING_CANCELLED &&
                status != Constants.BOOKING_REJECTED
            ) {
                used.add(code)
            }
        }
        return used
    }

    suspend fun getVoucherOverview(): Result<VoucherOverview> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val user = getCurrentUser().getOrThrow()
            val snap = firestore.collection(Constants.COLLECTION_PROMOTIONS)
                .limit(100)
                .get()
                .await()
            val allPromos = snap.documents.mapNotNull { doc ->
                val isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                doc.toObject(Promotion::class.java)?.copy(
                    id = doc.id,
                    code = doc.getString("code").orEmpty().trim().uppercase(),
                    isActive = isActive
                )
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }

            val activePromos = allPromos.filter { it.isActive && it.code.isNotBlank() }
            val usedCodes = getUsedPromoCodesInternal(uid, user)
            val savedCodes = user.savedPromoCodes
                .map { it.trim().uppercase() }
                .filter { it.isNotEmpty() && !usedCodes.contains(it) }
                .toSet()

            val availablePromotions = activePromos.filter { !usedCodes.contains(it.code) }
            val savedVouchers = availablePromotions.filter { savedCodes.contains(it.code) }

            val promoByCode = allPromos.filter { it.code.isNotBlank() }.associateBy { it.code }
            val usedPromotions = usedCodes.sorted().map { code ->
                promoByCode[code] ?: Promotion(
                    code = code,
                    title = "Mã ưu đãi đã sử dụng",
                    description = "Bạn đã sử dụng mã này cho một đơn đặt dịch vụ trước đó.",
                    isActive = false
                )
            }

            Result.success(
                VoucherOverview(
                    availablePromotions = availablePromotions,
                    savedVouchers = savedVouchers,
                    usedPromotions = usedPromotions,
                    savedPromoCodes = savedCodes,
                    usedPromoCodes = usedCodes
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải danh sách ưu đãi."))
        }
    }

    suspend fun savePromotion(code: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val normalized = code.trim().uppercase()
            if (normalized.isEmpty()) {
                return Result.failure(Exception("Mã khuyến mãi không hợp lệ."))
            }
            val user = getCurrentUser().getOrThrow()
            val usedCodes = getUsedPromoCodesInternal(uid, user)
            if (usedCodes.contains(normalized)) {
                return Result.failure(Exception("Bạn đã sử dụng mã $normalized rồi. Mỗi tài khoản chỉ dùng được 1 lần."))
            }
            val activeList = getActivePromotions().getOrThrow()
            if (activeList.none { it.code == normalized }) {
                return Result.failure(Exception("Mã khuyến mãi không tồn tại hoặc đã kết thúc."))
            }
            firestore.collection(Constants.COLLECTION_USERS).document(uid)
                .update("savedPromoCodes", FieldValue.arrayUnion(normalized))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể lưu mã ưu đãi."))
        }
    }

    // --- Complaints ---
    suspend fun submitComplaint(bookingId: String, providerId: String?, content: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val text = content.trim()
            if (text.length < 5) {
                return Result.failure(Exception("Nội dung khiếu nại tối thiểu 5 ký tự."))
            }
            val ref = firestore.collection(Constants.COLLECTION_COMPLAINTS).document()
            val complaint = Complaint(
                id = ref.id,
                bookingId = bookingId,
                customerId = uid,
                providerId = providerId,
                content = text,
                status = "OPEN",
                createdAt = Timestamp.now()
            )
            ref.set(complaint).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể gửi khiếu nại."))
        }
    }

    // --- Reports ---
    suspend fun submitReport(targetType: String, targetId: String, reason: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val text = reason.trim()
            if (text.length < 5) {
                return Result.failure(Exception("Vui lòng nhập lý do tối thiểu 5 ký tự."))
            }
            val ref = firestore.collection(Constants.COLLECTION_REPORTS).document()
            val report = Report(
                id = ref.id,
                reporterId = uid,
                reporterRole = Constants.ROLE_CUSTOMER,
                targetType = targetType,
                targetId = targetId,
                reason = text,
                status = "OPEN",
                createdAt = Timestamp.now()
            )
            ref.set(report).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể gửi báo cáo."))
        }
    }

    // --- Favorites ---
    suspend fun toggleFavoriteService(serviceId: String): Result<Boolean> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val userRef = firestore.collection(Constants.COLLECTION_USERS).document(uid)
            val user = userRef.get().await().toObject(User::class.java)
                ?: return Result.failure(Exception("Không tìm thấy hồ sơ."))
            val isNowFavorite = if (user.favoriteServiceIds.contains(serviceId)) {
                userRef.update("favoriteServiceIds", FieldValue.arrayRemove(serviceId)).await()
                false
            } else {
                userRef.update("favoriteServiceIds", FieldValue.arrayUnion(serviceId)).await()
                true
            }
            Result.success(isNowFavorite)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể cập nhật yêu thích."))
        }
    }

    suspend fun getFavoriteServices(): Result<List<ServiceItem>> {
        return try {
            val user = getCurrentUser().getOrThrow()
            if (user.favoriteServiceIds.isEmpty()) return Result.success(emptyList())
            val services = getServices().getOrThrow()
            val favorites = services.filter { user.favoriteServiceIds.contains(it.id) }
            Result.success(favorites)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải dịch vụ yêu thích."))
        }
    }

    suspend fun markAllNotificationsRead(): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val snap = firestore.collection(Constants.COLLECTION_NOTIFICATIONS)
                .whereEqualTo("recipientId", uid)
                .get()
                .await()
            val unread = snap.documents.filter { doc ->
                !(doc.getBoolean("isRead") ?: doc.getBoolean("read") ?: false)
            }
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = firestore.batch()
            unread.forEach { doc -> batch.update(doc.reference, "isRead", true) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể đánh dấu tất cả đã đọc."))
        }
    }

    suspend fun getUnreadNotificationCount(): Int {
        return try {
            val uid = currentUid() ?: return 0
            val snap = firestore.collection(Constants.COLLECTION_NOTIFICATIONS)
                .whereEqualTo("recipientId", uid)
                .limit(50)
                .get()
                .await()
            snap.documents.count { doc ->
                !(doc.getBoolean("isRead") ?: doc.getBoolean("read") ?: false)
            }
        } catch (_: Exception) {
            0
        }
    }

    class PromoNotSavedException(val promo: Promotion) :
        Exception("Bạn chưa lưu mã ${promo.code.trim().uppercase()}. Vui lòng nhận/lưu mã trước khi sử dụng.")

    suspend fun findPromotionByCode(code: String): Result<Promotion> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val normalized = code.trim().uppercase()
            if (normalized.isEmpty()) return Result.failure(Exception("Vui lòng nhập mã khuyến mãi."))
            val user = getCurrentUser().getOrThrow()
            val usedCodes = getUsedPromoCodesInternal(uid, user)
            if (usedCodes.contains(normalized)) {
                return Result.failure(Exception("Bạn đã sử dụng mã khuyến mãi này rồi. Mỗi tài khoản chỉ được dùng 1 lần."))
            }
            val list = getActivePromotions().getOrThrow()
            val promo = list.firstOrNull { it.code.trim().uppercase() == normalized }
                ?: return Result.failure(Exception("Mã khuyến mãi không tồn tại hoặc đã hết hạn."))
            val savedCodes = user.savedPromoCodes.map { it.trim().uppercase() }.toSet()
            if (!savedCodes.contains(normalized)) {
                return Result.failure(PromoNotSavedException(promo))
            }
            Result.success(promo)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể kiểm tra mã khuyến mãi."))
        }
    }
}
