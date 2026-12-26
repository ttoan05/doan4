package com.example.homeservice.data.model

import com.example.homeservice.utils.Constants
import com.google.firebase.Timestamp

/**
 * Thong tin tai khoan chung trong collection `users/{uid}`.
 * KHONG bao gio luu mat khau trong Firestore.
 */
data class User(
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val phone: String = "",
    val avatarUrl: String = "",
    val role: String = Constants.ROLE_CUSTOMER,
    val accountStatus: String = Constants.ACCOUNT_ACTIVE,
    val fcmTokens: List<String> = emptyList(),
    val favoriteServiceIds: List<String> = emptyList(),
    val savedPromoCodes: List<String> = emptyList(),
    val usedPromoCodes: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

/**
 * Phien dang nhap da xac thuc dung cho dieu huong UI.
 */
data class AuthSession(
    val user: User,
    val effectiveRole: String,
    val verificationStatus: String? = null
)
