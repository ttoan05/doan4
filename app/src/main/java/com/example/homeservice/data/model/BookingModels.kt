package com.example.homeservice.data.model

import com.example.homeservice.utils.Constants
import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName

data class Booking(
    val id: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val providerId: String? = null,
    val providerName: String? = null,
    val preferredProviderId: String? = null,
    val serviceId: String = "",
    val serviceName: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val referencePrice: Double = 0.0,
    val promoCode: String = "",
    val discountAmount: Double = 0.0,
    val estimatedTotal: Double = 0.0,
    val addressSnapshot: AddressSnapshot = AddressSnapshot(),
    val scheduledAt: Timestamp? = null,
    val note: String = "",
    val status: String = Constants.BOOKING_PENDING,
    val completionRequested: Boolean = false,
    val completionRequestedAt: Timestamp? = null,
    val customerConfirmedAt: Timestamp? = null,
    val cancelReason: String = "",
    val hasReview: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class BookingStatusHistory(
    val id: String = "",
    val bookingId: String = "",
    val fromStatus: String = "",
    val toStatus: String = "",
    val changedBy: String = "",
    val changedByRole: String = "",
    val note: String = "",
    val createdAt: Timestamp? = null
)

data class Review(
    val id: String = "",
    val bookingId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val providerId: String = "",
    val serviceId: String = "",
    val serviceName: String = "",
    val rating: Int = 5,
    val comment: String = "",
    val createdAt: Timestamp? = null
)

data class NotificationItem(
    val id: String = "",
    val recipientId: String = "",
    val type: String = "",
    val title: String = "",
    val body: String = "",
    val targetType: String = "",
    val targetId: String = "",
    @get:PropertyName("isRead")
    @field:PropertyName("isRead")
    val isRead: Boolean = false,
    val createdAt: Timestamp? = null
)

data class Conversation(
    val id: String = "",
    val bookingId: String = "",
    val participantIds: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastMessageAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class Message(
    val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val text: String = "",
    @get:PropertyName("isRead")
    @field:PropertyName("isRead")
    val isRead: Boolean = false,
    val createdAt: Timestamp? = null
)

/**
 * Thong tin cong khai de hien thi tho tren danh sach va ho so cong khai.
 */
data class ProviderPublicInfo(
    val providerId: String = "",
    val fullName: String = "",
    val avatarUrl: String = "",
    val bio: String = "",
    val skills: List<String> = emptyList(),
    val serviceIds: List<String> = emptyList(),
    val servicePrices: Map<String, Double> = emptyMap(),
    @get:PropertyName("isAvailable")
    @field:PropertyName("isAvailable")
    val isAvailable: Boolean = false,
    val ratingAvg: Double = 0.0,
    val ratingCount: Int = 0
)
