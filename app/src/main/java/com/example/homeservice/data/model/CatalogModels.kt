package com.example.homeservice.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName

data class Category(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val iconUrl: String = "",
    @get:PropertyName("isActive")
    @field:PropertyName("isActive")
    val isActive: Boolean = true,
    val order: Int = 0,
    val createdAt: Timestamp? = null
)

data class ServiceItem(
    val id: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val name: String = "",
    val description: String = "",
    val basePrice: Double = 0.0,
    val imageUrl: String = "",
    @get:PropertyName("isFeatured")
    @field:PropertyName("isFeatured")
    val isFeatured: Boolean = false,
    @get:PropertyName("isActive")
    @field:PropertyName("isActive")
    val isActive: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class Address(
    val id: String = "",
    val userId: String = "",
    val label: String = "",
    val recipientName: String = "",
    val phone: String = "",
    val fullAddress: String = "",
    @get:PropertyName("isDefault")
    @field:PropertyName("isDefault")
    val isDefault: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class AddressSnapshot(
    val label: String = "",
    val recipientName: String = "",
    val phone: String = "",
    val fullAddress: String = ""
)
