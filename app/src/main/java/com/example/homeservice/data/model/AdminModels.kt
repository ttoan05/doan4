package com.example.homeservice.data.model

import com.google.firebase.Timestamp

data class AdminLog(
    val id: String = "",
    val adminId: String = "",
    val adminName: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val detail: String = "",
    val createdAt: Timestamp? = null
)

data class AdminDashboardStats(
    val totalUsers: Int = 0,
    val totalCustomers: Int = 0,
    val totalProviders: Int = 0,
    val pendingProviders: Int = 0,
    val activeServices: Int = 0,
    val totalCategories: Int = 0,
    val totalBookings: Int = 0,
    val pendingBookings: Int = 0,
    val activeBookings: Int = 0,
    val completedBookings: Int = 0,
    val openComplaints: Int = 0,
    val openReports: Int = 0,
    val completedRevenue: Double = 0.0
)

data class ProviderVerificationItem(
    val profile: ProviderProfile,
    val user: User?
)
