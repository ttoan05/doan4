package com.example.homeservice.utils

object Constants {
    // Firestore collections (15 collections)
    const val COLLECTION_USERS = "users"
    const val COLLECTION_PROVIDER_PROFILES = "providerProfiles"
    const val COLLECTION_CATEGORIES = "categories"
    const val COLLECTION_SERVICES = "services"
    const val COLLECTION_ADDRESSES = "addresses"
    const val COLLECTION_BOOKINGS = "bookings"
    const val COLLECTION_BOOKING_STATUS_HISTORY = "bookingStatusHistory"
    const val COLLECTION_CONVERSATIONS = "conversations"
    const val COLLECTION_MESSAGES = "messages"
    const val COLLECTION_REVIEWS = "reviews"
    const val COLLECTION_NOTIFICATIONS = "notifications"
    const val COLLECTION_REPORTS = "reports"
    const val COLLECTION_COMPLAINTS = "complaints"
    const val COLLECTION_PROMOTIONS = "promotions"
    const val COLLECTION_ADMIN_LOGS = "adminLogs"

    // Roles
    const val ROLE_CUSTOMER = "CUSTOMER"
    const val ROLE_PROVIDER = "PROVIDER"
    const val ROLE_ADMIN = "ADMIN"

    // Account status
    const val ACCOUNT_ACTIVE = "ACTIVE"
    const val ACCOUNT_LOCKED = "LOCKED"

    // Provider verification status
    const val VERIFICATION_PENDING = "PENDING"
    const val VERIFICATION_APPROVED = "APPROVED"
    const val VERIFICATION_REJECTED = "REJECTED"

    // Booking status
    const val BOOKING_PENDING = "PENDING"
    const val BOOKING_ACCEPTED = "ACCEPTED"
    const val BOOKING_IN_PROGRESS = "IN_PROGRESS"
    const val BOOKING_COMPLETED = "COMPLETED"
    const val BOOKING_REJECTED = "REJECTED"
    const val BOOKING_CANCELLED = "CANCELLED"

    // Intent extras
    const val EXTRA_ROLE = "extra_role"
    const val EXTRA_FULL_NAME = "extra_full_name"
    const val EXTRA_EMAIL = "extra_email"
    const val EXTRA_STATUS_TITLE = "extra_status_title"
    const val EXTRA_STATUS_MESSAGE = "extra_status_message"

    const val EXTRA_SERVICE_ID = "extra_service_id"
    const val EXTRA_SERVICE_NAME = "extra_service_name"
    const val EXTRA_CATEGORY_ID = "extra_category_id"
    const val EXTRA_CATEGORY_NAME = "extra_category_name"
    const val EXTRA_BASE_PRICE = "extra_base_price"
    const val EXTRA_PROVIDER_ID = "extra_provider_id"
    const val EXTRA_PROVIDER_NAME = "extra_provider_name"
    const val EXTRA_BOOKING_ID = "extra_booking_id"
    const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
    const val EXTRA_CHAT_TITLE = "extra_chat_title"
    const val EXTRA_SELECT_ADDRESS_MODE = "extra_select_address_mode"
    const val EXTRA_SELECTED_ADDRESS_ID = "extra_selected_address_id"
    const val EXTRA_OPEN_SERVICES_TAB = "extra_open_services_tab"

    // Cloudinary (unsigned upload - thay the Firebase Storage)
    const val CLOUDINARY_CLOUD_NAME = "fbqfrdpl"
    const val CLOUDINARY_UPLOAD_PRESET = "homeservice_unsigned"
    const val CLOUDINARY_UPLOAD_URL =
        "https://api.cloudinary.com/v1_1/$CLOUDINARY_CLOUD_NAME/image/upload"
    const val CLOUDINARY_FOLDER_ROOT = "homeservice"
    const val CLOUDINARY_FOLDER_AVATARS = "homeservice/avatars"
    const val CLOUDINARY_FOLDER_CATEGORIES = "homeservice/categories"
    const val CLOUDINARY_FOLDER_SERVICES = "homeservice/services"
}
