package com.example.homeservice.data.model

import com.example.homeservice.utils.Constants
import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName

/**
 * Ho so chuyen mon cua Provider trong collection `providerProfiles/{uid}`.
 * Khi moi dang ky, trang thai mac dinh luon la PENDING (cho Admin duyet).
 */
data class ProviderProfile(
    val providerId: String = "",
    val bio: String = "",
    val skills: List<String> = emptyList(),
    val serviceIds: List<String> = emptyList(),
    val servicePrices: Map<String, Double> = emptyMap(),
    @get:PropertyName("isAvailable")
    @field:PropertyName("isAvailable")
    val isAvailable: Boolean = false,
    val verificationStatus: String = Constants.VERIFICATION_PENDING,
    val verificationDocs: List<String> = emptyList(),
    val ratingAvg: Double = 0.0,
    val ratingCount: Int = 0,
    val adminNote: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)
