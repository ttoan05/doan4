package com.example.homeservice.data.repository

import com.example.homeservice.data.model.AddressSnapshot
import com.example.homeservice.data.model.Booking
import com.example.homeservice.data.model.BookingStatusHistory
import com.example.homeservice.data.model.Promotion
import com.example.homeservice.data.model.Review
import com.example.homeservice.data.model.User
import com.example.homeservice.utils.Constants
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class BookingRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun currentUid(): String? = auth.currentUser?.uid

    suspend fun createBooking(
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
    ): Result<String> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val userRef = firestore.collection(Constants.COLLECTION_USERS).document(uid)
            val userDoc = userRef.get().await()
            val user = userDoc.toObject(User::class.java)
                ?: return Result.failure(Exception("Không tìm thấy tài khoản."))
            if (user.accountStatus == Constants.ACCOUNT_LOCKED) {
                return Result.failure(Exception("Tài khoản đã bị khóa, không thể đặt dịch vụ."))
            }

            val normalizedPromo = promoCode.trim().uppercase()
            var safeDiscount = 0.0
            if (normalizedPromo.isNotEmpty()) {
                // Reject if this account already used this promo in a non-cancelled/non-rejected booking
                val existingBookings = firestore.collection(Constants.COLLECTION_BOOKINGS)
                    .whereEqualTo("customerId", uid)
                    .limit(200)
                    .get()
                    .await()
                val alreadyUsedInBookings = existingBookings.documents.any { doc ->
                    val status = doc.getString("status").orEmpty()
                    val code = doc.getString("promoCode").orEmpty().trim().uppercase()
                    code == normalizedPromo &&
                        status != Constants.BOOKING_CANCELLED &&
                        status != Constants.BOOKING_REJECTED
                }
                if (alreadyUsedInBookings) {
                    return Result.failure(Exception("Bạn đã sử dụng mã $normalizedPromo rồi. Mỗi tài khoản chỉ được dùng 1 lần."))
                }

                // Re-verify promo is active and compute authoritative discount
                val promosSnap = firestore.collection(Constants.COLLECTION_PROMOTIONS)
                    .limit(100)
                    .get()
                    .await()
                val promo = promosSnap.documents.mapNotNull { doc ->
                    val isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                    if (!isActive) return@mapNotNull null
                    doc.toObject(Promotion::class.java)?.copy(
                        id = doc.id,
                        code = doc.getString("code").orEmpty().trim().uppercase(),
                        isActive = true
                    )
                }.firstOrNull { it.code == normalizedPromo }
                    ?: return Result.failure(Exception("Mã khuyến mãi $normalizedPromo không tồn tại hoặc đã hết hạn."))

                safeDiscount = if (promo.discountType.equals("PERCENT", ignoreCase = true)) {
                    (referencePrice * promo.discountValue / 100.0).coerceIn(0.0, referencePrice)
                } else {
                    promo.discountValue.coerceIn(0.0, referencePrice)
                }
            }

            val now = Timestamp.now()
            val bookingRef = firestore.collection(Constants.COLLECTION_BOOKINGS).document()
            val historyRef = firestore.collection(Constants.COLLECTION_BOOKING_STATUS_HISTORY).document()
            val estimatedTotal = (referencePrice - safeDiscount).coerceAtLeast(0.0)

            val booking = Booking(
                id = bookingRef.id,
                customerId = uid,
                customerName = user.fullName,
                customerPhone = user.phone,
                providerId = null,
                providerName = null,
                preferredProviderId = preferredProviderId?.takeIf { it.isNotBlank() },
                serviceId = serviceId,
                serviceName = serviceName,
                categoryId = categoryId,
                categoryName = categoryName,
                referencePrice = referencePrice,
                promoCode = normalizedPromo,
                discountAmount = safeDiscount,
                estimatedTotal = estimatedTotal,
                addressSnapshot = addressSnapshot,
                scheduledAt = scheduledAt,
                note = note.trim(),
                status = Constants.BOOKING_PENDING,
                completionRequested = false,
                hasReview = false,
                createdAt = now,
                updatedAt = now
            )

            val history = BookingStatusHistory(
                id = historyRef.id,
                bookingId = bookingRef.id,
                fromStatus = "",
                toStatus = Constants.BOOKING_PENDING,
                changedBy = uid,
                changedByRole = Constants.ROLE_CUSTOMER,
                note = if (normalizedPromo.isNotEmpty()) {
                    "Khách hàng gửi yêu cầu đặt dịch vụ (Áp dụng mã $normalizedPromo)."
                } else {
                    "Khách hàng gửi yêu cầu đặt dịch vụ."
                },
                createdAt = now
            )

            firestore.runTransaction { tx ->
                val freshUserSnap = tx.get(userRef)
                val freshUser = freshUserSnap.toObject(User::class.java)
                    ?: throw IllegalStateException("Không tìm thấy tài khoản.")
                if (freshUser.accountStatus == Constants.ACCOUNT_LOCKED) {
                    throw IllegalStateException("Tài khoản đã bị khóa, không thể đặt dịch vụ.")
                }
                if (normalizedPromo.isNotEmpty()) {
                    val alreadyUsed = freshUser.usedPromoCodes.any {
                        it.trim().uppercase() == normalizedPromo
                    }
                    if (alreadyUsed) {
                        throw IllegalStateException("Bạn đã sử dụng mã $normalizedPromo rồi. Mỗi tài khoản chỉ được dùng 1 lần.")
                    }
                    val isSaved = freshUser.savedPromoCodes.any {
                        it.trim().uppercase() == normalizedPromo
                    }
                    if (!isSaved) {
                        throw IllegalStateException("Bạn chưa lưu mã $normalizedPromo. Vui lòng nhận/lưu mã vào Voucher trước khi sử dụng.")
                    }
                    // Consume promo only for this user account; promotions collection remains active for other accounts
                    tx.update(
                        userRef,
                        mapOf(
                            "usedPromoCodes" to FieldValue.arrayUnion(normalizedPromo),
                            "savedPromoCodes" to FieldValue.arrayRemove(normalizedPromo),
                            "updatedAt" to now
                        )
                    )
                }
                tx.set(bookingRef, booking)
                tx.set(historyRef, history)
            }.await()

            Result.success(bookingRef.id)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tạo đơn đặt dịch vụ."))
        }
    }

    suspend fun getCustomerBookings(): Result<List<Booking>> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val snap = firestore.collection(Constants.COLLECTION_BOOKINGS)
                .whereEqualTo("customerId", uid)
                .limit(100)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(Booking::class.java)?.copy(id = doc.id)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải danh sách đơn đặt."))
        }
    }

    fun observeBooking(bookingId: String): Flow<Result<Booking>> = callbackFlow {
        val reg = firestore.collection(Constants.COLLECTION_BOOKINGS)
            .document(bookingId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    trySend(Result.failure(Exception(error.message ?: "Lỗi tải đơn.")))
                    return@addSnapshotListener
                }
                val booking = snap?.toObject(Booking::class.java)?.copy(id = snap.id)
                if (booking != null) {
                    trySend(Result.success(booking))
                } else {
                    trySend(Result.failure(Exception("Đơn đặt dịch vụ không tồn tại.")))
                }
            }
        awaitClose { reg.remove() }
    }

    suspend fun getBookingHistory(bookingId: String): Result<List<BookingStatusHistory>> {
        return try {
            val snap = firestore.collection(Constants.COLLECTION_BOOKING_STATUS_HISTORY)
                .whereEqualTo("bookingId", bookingId)
                .limit(50)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(BookingStatusHistory::class.java)?.copy(id = doc.id)
            }.sortedBy { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải lịch sử trạng thái."))
        }
    }

    suspend fun cancelBooking(bookingId: String, reason: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val bookingRef = firestore.collection(Constants.COLLECTION_BOOKINGS).document(bookingId)
            val historyRef = firestore.collection(Constants.COLLECTION_BOOKING_STATUS_HISTORY).document()
            val userRef = firestore.collection(Constants.COLLECTION_USERS).document(uid)
            val now = Timestamp.now()

            firestore.runTransaction { tx ->
                val snap = tx.get(bookingRef)
                val userSnap = tx.get(userRef)
                val current = snap.toObject(Booking::class.java)
                    ?: throw IllegalStateException("Đơn không tồn tại.")
                if (current.customerId != uid) {
                    throw IllegalStateException("Bạn không có quyền hủy đơn này.")
                }
                if (current.status != Constants.BOOKING_PENDING && current.status != Constants.BOOKING_ACCEPTED) {
                    throw IllegalStateException("Chỉ có thể hủy đơn ở trạng thái Chờ nhận hoặc Đã nhận.")
                }
                tx.update(
                    bookingRef,
                    mapOf(
                        "status" to Constants.BOOKING_CANCELLED,
                        "cancelReason" to reason.trim(),
                        "updatedAt" to now
                    )
                )
                tx.set(
                    historyRef,
                    BookingStatusHistory(
                        id = historyRef.id,
                        bookingId = bookingId,
                        fromStatus = current.status,
                        toStatus = Constants.BOOKING_CANCELLED,
                        changedBy = uid,
                        changedByRole = Constants.ROLE_CUSTOMER,
                        note = reason.trim().ifBlank { "Khách hàng hủy đơn." },
                        createdAt = now
                    )
                )
                val usedCode = current.promoCode.trim().uppercase()
                if (usedCode.isNotEmpty() && userSnap.exists()) {
                    tx.update(
                        userRef,
                        mapOf(
                            "usedPromoCodes" to FieldValue.arrayRemove(usedCode),
                            "savedPromoCodes" to FieldValue.arrayUnion(usedCode),
                            "updatedAt" to now
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể hủy đơn."))
        }
    }

    suspend fun confirmCompleted(bookingId: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val bookingRef = firestore.collection(Constants.COLLECTION_BOOKINGS).document(bookingId)
            val historyRef = firestore.collection(Constants.COLLECTION_BOOKING_STATUS_HISTORY).document()
            val now = Timestamp.now()

            firestore.runTransaction { tx ->
                val snap = tx.get(bookingRef)
                val current = snap.toObject(Booking::class.java)
                    ?: throw IllegalStateException("Đơn không tồn tại.")
                if (current.customerId != uid) {
                    throw IllegalStateException("Bạn không có quyền xác nhận đơn này.")
                }
                if (current.status != Constants.BOOKING_IN_PROGRESS || !current.completionRequested) {
                    throw IllegalStateException("Đơn chưa ở trạng thái chờ xác nhận hoàn thành.")
                }
                tx.update(
                    bookingRef,
                    mapOf(
                        "status" to Constants.BOOKING_COMPLETED,
                        "customerConfirmedAt" to now,
                        "updatedAt" to now
                    )
                )
                tx.set(
                    historyRef,
                    BookingStatusHistory(
                        id = historyRef.id,
                        bookingId = bookingId,
                        fromStatus = Constants.BOOKING_IN_PROGRESS,
                        toStatus = Constants.BOOKING_COMPLETED,
                        changedBy = uid,
                        changedByRole = Constants.ROLE_CUSTOMER,
                        note = "Khách hàng xác nhận hoàn thành công việc.",
                        createdAt = now
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể xác nhận hoàn thành."))
        }
    }

    suspend fun submitReview(booking: Booking, rating: Int, comment: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            if (booking.customerId != uid) {
                return Result.failure(Exception("Bạn không có quyền đánh giá đơn này."))
            }
            if (booking.status != Constants.BOOKING_COMPLETED) {
                return Result.failure(Exception("Chỉ được đánh giá đơn đã hoàn thành."))
            }
            val providerId = booking.providerId
                ?: return Result.failure(Exception("Đơn chưa có thông tin thợ để đánh giá."))

            val reviewRef = firestore.collection(Constants.COLLECTION_REVIEWS).document(booking.id)
            val bookingRef = firestore.collection(Constants.COLLECTION_BOOKINGS).document(booking.id)
            val now = Timestamp.now()

            firestore.runTransaction { tx ->
                if (tx.get(reviewRef).exists()) {
                    throw IllegalStateException("Đơn hàng này đã được đánh giá rồi.")
                }
                val review = Review(
                    id = booking.id,
                    bookingId = booking.id,
                    customerId = uid,
                    customerName = booking.customerName,
                    providerId = providerId,
                    serviceId = booking.serviceId,
                    serviceName = booking.serviceName,
                    rating = rating.coerceIn(1, 5),
                    comment = comment.trim(),
                    createdAt = now
                )
                tx.set(reviewRef, review)
                tx.update(bookingRef, mapOf("hasReview" to true, "updatedAt" to now))
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể gửi đánh giá."))
        }
    }
}
