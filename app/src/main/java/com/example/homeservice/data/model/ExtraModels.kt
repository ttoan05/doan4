package com.example.homeservice.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName

data class Promotion(
    val id: String = "",
    val code: String = "",
    val title: String = "",
    val description: String = "",
    val discountType: String = "PERCENT", // PERCENT or FIXED
    val discountValue: Double = 0.0,
    @get:PropertyName("isActive")
    @field:PropertyName("isActive")
    val isActive: Boolean = true,
    val createdAt: Timestamp? = null
)

data class VoucherOverview(
    val availablePromotions: List<Promotion> = emptyList(),
    val savedVouchers: List<Promotion> = emptyList(),
    val usedPromotions: List<Promotion> = emptyList(),
    val savedPromoCodes: Set<String> = emptySet(),
    val usedPromoCodes: Set<String> = emptySet()
)

data class Complaint(
    val id: String = "",
    val bookingId: String = "",
    val customerId: String = "",
    val providerId: String? = null,
    val content: String = "",
    val status: String = "OPEN",
    val resolution: String = "",
    val createdAt: Timestamp? = null
)

data class Report(
    val id: String = "",
    val reporterId: String = "",
    val reporterRole: String = "CUSTOMER",
    val targetType: String = "PROVIDER",
    val targetId: String = "",
    val reason: String = "",
    val status: String = "OPEN",
    val adminNote: String = "",
    val createdAt: Timestamp? = null
)
