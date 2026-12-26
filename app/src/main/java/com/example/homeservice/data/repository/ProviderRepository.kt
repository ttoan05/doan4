package com.example.homeservice.data.repository

import com.example.homeservice.data.model.Booking
import com.example.homeservice.data.model.BookingStatusHistory
import com.example.homeservice.data.model.NotificationItem
import com.example.homeservice.data.model.ProviderProfile
import com.example.homeservice.data.model.Review
import com.example.homeservice.data.model.ServiceItem
import com.example.homeservice.data.model.User
import com.example.homeservice.utils.Constants
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

data class ProviderDashboardData(
    val user: User,
    val profile: ProviderProfile,
    val availableJobs: List<Booking>,
    val myBookings: List<Booking>,
    val completedCount: Int,
    val inProgressCount: Int,
    val acceptedCount: Int,
    val directRequestCount: Int,
    val totalEarnings: Double,
    val ratingAvg: Double,
    val ratingCount: Int
)

class ProviderRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun currentUid(): String? = auth.currentUser?.uid

    suspend fun getCurrentUser(): Result<User> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val doc = firestore.collection(Constants.COLLECTION_USERS).document(uid).get().await()
            val user = doc.toObject(User::class.java)?.copy(uid = doc.id)
                ?: return Result.failure(Exception("Không tìm thấy tài khoản."))
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải thông tin tài khoản."))
        }
    }

    suspend fun getProviderProfile(): Result<ProviderProfile> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val doc = firestore.collection(Constants.COLLECTION_PROVIDER_PROFILES)
                .document(uid).get().await()
            val isAvail = doc.getBoolean("isAvailable") ?: doc.getBoolean("available") ?: false
            val profile = doc.toObject(ProviderProfile::class.java)?.copy(
                providerId = doc.id,
                isAvailable = isAvail
            ) ?: ProviderProfile(providerId = uid)
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải hồ sơ thợ."))
        }
    }

    suspend fun getDashboardData(): Result<ProviderDashboardData> {
        return try {
            val user = getCurrentUser().getOrThrow()
            val profile = getProviderProfile().getOrThrow()
            val available = getAvailableJobs(profile.serviceIds).getOrDefault(emptyList())
            val myBookings = getMyBookings().getOrDefault(emptyList())
            val reviews = getProviderReviews().getOrDefault(emptyList())

            val completed = myBookings.filter { it.status == Constants.BOOKING_COMPLETED }
            val inProgress = myBookings.count { it.status == Constants.BOOKING_IN_PROGRESS }
            val accepted = myBookings.count { it.status == Constants.BOOKING_ACCEPTED }
            val directCount = available.count { it.preferredProviderId == user.uid }
            val earnings = completed.sumOf { booking ->
                if (booking.estimatedTotal > 0.0) booking.estimatedTotal else booking.referencePrice
            }

            val ratingAvg = if (reviews.isNotEmpty()) {
                reviews.map { it.rating }.average()
            } else {
                profile.ratingAvg
            }
            val ratingCount = if (reviews.isNotEmpty()) reviews.size else profile.ratingCount

            Result.success(
                ProviderDashboardData(
                    user = user,
                    profile = profile,
                    availableJobs = available,
                    myBookings = myBookings,
                    completedCount = completed.size,
                    inProgressCount = inProgress,
                    acceptedCount = accepted,
                    directRequestCount = directCount,
                    totalEarnings = earnings,
                    ratingAvg = ratingAvg,
                    ratingCount = ratingCount
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải bảng điều khiển thợ."))
        }
    }

    suspend fun toggleAvailability(isAvailable: Boolean): Result<Boolean> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            firestore.collection(Constants.COLLECTION_PROVIDER_PROFILES)
                .document(uid)
                .update(
                    mapOf(
                        "isAvailable" to isAvailable,
                        "updatedAt" to Timestamp.now()
                    )
                ).await()
            Result.success(isAvailable)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể cập nhật trạng thái nhận việc."))
        }
    }

    suspend fun updateProfile(
        fullName: String,
        phone: String,
        bio: String,
        skills: List<String>,
        serviceIds: List<String>
    ): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val now = Timestamp.now()
            val batch = firestore.batch()
            val userRef = firestore.collection(Constants.COLLECTION_USERS).document(uid)
            val profileRef = firestore.collection(Constants.COLLECTION_PROVIDER_PROFILES).document(uid)

            batch.update(
                userRef,
                mapOf(
                    "fullName" to fullName.trim(),
                    "phone" to phone.trim(),
                    "updatedAt" to now
                )
            )
            batch.update(
                profileRef,
                mapOf(
                    "bio" to bio.trim(),
                    "skills" to skills,
                    "serviceIds" to serviceIds,
                    "updatedAt" to now
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể cập nhật hồ sơ thợ."))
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

    suspend fun getAvailableJobs(serviceIds: List<String> = emptyList()): Result<List<Booking>> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val snap = firestore.collection(Constants.COLLECTION_BOOKINGS)
                .whereEqualTo("status", Constants.BOOKING_PENDING)
                .limit(100)
                .get()
                .await()

            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(Booking::class.java)?.copy(id = doc.id)
            }.filter { booking ->
                booking.providerId.isNullOrBlank() &&
                    (booking.preferredProviderId.isNullOrBlank() || booking.preferredProviderId == uid) &&
                    (booking.preferredProviderId == uid || serviceIds.isEmpty() || serviceIds.contains(booking.serviceId))
            }.sortedWith(
                compareByDescending<Booking> { it.preferredProviderId == uid }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )

            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải danh sách việc mới."))
        }
    }

    suspend fun getMyBookings(): Result<List<Booking>> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val snap = firestore.collection(Constants.COLLECTION_BOOKINGS)
                .whereEqualTo("providerId", uid)
                .limit(100)
                .get()
                .await()

            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(Booking::class.java)?.copy(id = doc.id)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }

            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải danh sách lịch việc."))
        }
    }

    suspend fun getProviderReviews(): Result<List<Review>> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val snap = firestore.collection(Constants.COLLECTION_REVIEWS)
                .whereEqualTo("providerId", uid)
                .limit(100)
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

    suspend fun getAllActiveServices(): Result<List<ServiceItem>> {
        return try {
            val snap = firestore.collection(Constants.COLLECTION_SERVICES)
                .limit(200)
                .get()
                .await()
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
            Result.failure(Exception(e.message ?: "Không thể tải danh sách dịch vụ."))
        }
    }

    suspend fun acceptBooking(bookingId: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val userDoc = firestore.collection(Constants.COLLECTION_USERS).document(uid).get().await()
            val providerName = userDoc.toObject(User::class.java)?.fullName?.ifBlank { "Thợ HomeService" }
                ?: "Thợ HomeService"

            val bookingRef = firestore.collection(Constants.COLLECTION_BOOKINGS).document(bookingId)
            val historyRef = firestore.collection(Constants.COLLECTION_BOOKING_STATUS_HISTORY).document()
            val now = Timestamp.now()
            var targetCustomerId = ""
            var serviceName = ""

            firestore.runTransaction { tx ->
                val snap = tx.get(bookingRef)
                val current = snap.toObject(Booking::class.java)
                    ?: throw IllegalStateException("Đơn không tồn tại.")
                if (current.status != Constants.BOOKING_PENDING || !current.providerId.isNullOrBlank()) {
                    throw IllegalStateException("Đơn này đã được thợ khác nhận hoặc đã hủy.")
                }
                if (!current.preferredProviderId.isNullOrBlank() && current.preferredProviderId != uid) {
                    throw IllegalStateException("Đơn này được đặt riêng cho thợ khác.")
                }
                targetCustomerId = current.customerId
                serviceName = current.serviceName

                tx.update(
                    bookingRef,
                    mapOf(
                        "providerId" to uid,
                        "providerName" to providerName,
                        "status" to Constants.BOOKING_ACCEPTED,
                        "updatedAt" to now
                    )
                )
                tx.set(
                    historyRef,
                    BookingStatusHistory(
                        id = historyRef.id,
                        bookingId = bookingId,
                        fromStatus = Constants.BOOKING_PENDING,
                        toStatus = Constants.BOOKING_ACCEPTED,
                        changedBy = uid,
                        changedByRole = Constants.ROLE_PROVIDER,
                        note = "Thợ $providerName đã nhận đơn.",
                        createdAt = now
                    )
                )
            }.await()

            sendNotificationSafe(
                recipientId = targetCustomerId,
                type = "BOOKING_ACCEPTED",
                title = "Thợ đã nhận đơn của bạn",
                body = "$providerName đã nhận yêu cầu \"$serviceName\".",
                bookingId = bookingId
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể nhận đơn."))
        }
    }

    suspend fun rejectBooking(bookingId: String, reason: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val bookingRef = firestore.collection(Constants.COLLECTION_BOOKINGS).document(bookingId)
            val historyRef = firestore.collection(Constants.COLLECTION_BOOKING_STATUS_HISTORY).document()
            val now = Timestamp.now()
            val cleanReason = reason.trim().ifBlank { "Thợ bận lịch, không thể nhận đơn." }
            var targetCustomerId = ""
            var serviceName = ""

            firestore.runTransaction { tx ->
                val snap = tx.get(bookingRef)
                val current = snap.toObject(Booking::class.java)
                    ?: throw IllegalStateException("Đơn không tồn tại.")
                val isDirect = current.preferredProviderId == uid
                val isAssigned = current.providerId == uid
                if (current.status != Constants.BOOKING_PENDING || (!isDirect && !isAssigned)) {
                    throw IllegalStateException("Chỉ có thể từ chối đơn được gửi trực tiếp cho bạn.")
                }
                targetCustomerId = current.customerId
                serviceName = current.serviceName

                tx.update(
                    bookingRef,
                    mapOf(
                        "status" to Constants.BOOKING_REJECTED,
                        "cancelReason" to cleanReason,
                        "updatedAt" to now
                    )
                )
                tx.set(
                    historyRef,
                    BookingStatusHistory(
                        id = historyRef.id,
                        bookingId = bookingId,
                        fromStatus = current.status,
                        toStatus = Constants.BOOKING_REJECTED,
                        changedBy = uid,
                        changedByRole = Constants.ROLE_PROVIDER,
                        note = cleanReason,
                        createdAt = now
                    )
                )
            }.await()

            sendNotificationSafe(
                recipientId = targetCustomerId,
                type = "BOOKING_REJECTED",
                title = "Thợ chưa thể nhận đơn",
                body = "Đơn \"$serviceName\" đã bị từ chối: $cleanReason",
                bookingId = bookingId
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể từ chối đơn."))
        }
    }

    suspend fun startBooking(bookingId: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val bookingRef = firestore.collection(Constants.COLLECTION_BOOKINGS).document(bookingId)
            val historyRef = firestore.collection(Constants.COLLECTION_BOOKING_STATUS_HISTORY).document()
            val now = Timestamp.now()
            var targetCustomerId = ""
            var serviceName = ""

            firestore.runTransaction { tx ->
                val snap = tx.get(bookingRef)
                val current = snap.toObject(Booking::class.java)
                    ?: throw IllegalStateException("Đơn không tồn tại.")
                if (current.providerId != uid) {
                    throw IllegalStateException("Bạn không phải thợ thực hiện đơn này.")
                }
                if (current.status != Constants.BOOKING_ACCEPTED) {
                    throw IllegalStateException("Chỉ có thể bắt đầu đơn ở trạng thái Đã nhận.")
                }
                targetCustomerId = current.customerId
                serviceName = current.serviceName

                tx.update(
                    bookingRef,
                    mapOf(
                        "status" to Constants.BOOKING_IN_PROGRESS,
                        "updatedAt" to now
                    )
                )
                tx.set(
                    historyRef,
                    BookingStatusHistory(
                        id = historyRef.id,
                        bookingId = bookingId,
                        fromStatus = Constants.BOOKING_ACCEPTED,
                        toStatus = Constants.BOOKING_IN_PROGRESS,
                        changedBy = uid,
                        changedByRole = Constants.ROLE_PROVIDER,
                        note = "Thợ đã bắt đầu thực hiện công việc.",
                        createdAt = now
                    )
                )
            }.await()

            sendNotificationSafe(
                recipientId = targetCustomerId,
                type = "BOOKING_IN_PROGRESS",
                title = "Thợ đang thực hiện công việc",
                body = "Đơn \"$serviceName\" đã được bắt đầu thực hiện.",
                bookingId = bookingId
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể bắt đầu công việc."))
        }
    }

    suspend fun requestCompletion(bookingId: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val bookingRef = firestore.collection(Constants.COLLECTION_BOOKINGS).document(bookingId)
            val historyRef = firestore.collection(Constants.COLLECTION_BOOKING_STATUS_HISTORY).document()
            val now = Timestamp.now()
            var targetCustomerId = ""
            var serviceName = ""

            firestore.runTransaction { tx ->
                val snap = tx.get(bookingRef)
                val current = snap.toObject(Booking::class.java)
                    ?: throw IllegalStateException("Đơn không tồn tại.")
                if (current.providerId != uid) {
                    throw IllegalStateException("Bạn không phải thợ thực hiện đơn này.")
                }
                if (current.status != Constants.BOOKING_IN_PROGRESS) {
                    throw IllegalStateException("Chỉ báo hoàn thành khi đơn đang thực hiện.")
                }
                targetCustomerId = current.customerId
                serviceName = current.serviceName

                tx.update(
                    bookingRef,
                    mapOf(
                        "completionRequested" to true,
                        "completionRequestedAt" to now,
                        "updatedAt" to now
                    )
                )
                tx.set(
                    historyRef,
                    BookingStatusHistory(
                        id = historyRef.id,
                        bookingId = bookingId,
                        fromStatus = Constants.BOOKING_IN_PROGRESS,
                        toStatus = Constants.BOOKING_IN_PROGRESS,
                        changedBy = uid,
                        changedByRole = Constants.ROLE_PROVIDER,
                        note = "Thợ đã báo hoàn thành, chờ khách hàng xác nhận.",
                        createdAt = now
                    )
                )
            }.await()

            sendNotificationSafe(
                recipientId = targetCustomerId,
                type = "BOOKING_COMPLETION_REQUESTED",
                title = "Thợ đã báo hoàn thành",
                body = "Vui lòng kiểm tra và xác nhận hoàn thành đơn \"$serviceName\".",
                bookingId = bookingId
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể gửi yêu cầu hoàn thành."))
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

    private suspend fun sendNotificationSafe(
        recipientId: String,
        type: String,
        title: String,
        body: String,
        bookingId: String
    ) {
        if (recipientId.isBlank()) return
        try {
            val ref = firestore.collection(Constants.COLLECTION_NOTIFICATIONS).document()
            val item = NotificationItem(
                id = ref.id,
                recipientId = recipientId,
                type = type,
                title = title,
                body = body,
                targetType = "BOOKING",
                targetId = bookingId,
                isRead = false,
                createdAt = Timestamp.now()
            )
            ref.set(item).await()
        } catch (_: Exception) {
            // Best-effort notification: ignore if rules disallow client-side notification writes.
        }
    }
}
