package com.example.homeservice.data.remote

import com.example.homeservice.data.model.ProviderProfile
import com.example.homeservice.data.model.User
import com.example.homeservice.utils.Constants
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class FirestoreUserSource(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun createUser(user: User) {
        val now = Timestamp.now()
        val data = hashMapOf(
            "uid" to user.uid,
            "email" to user.email,
            "fullName" to user.fullName,
            "phone" to user.phone,
            "avatarUrl" to user.avatarUrl,
            "role" to user.role,
            "accountStatus" to Constants.ACCOUNT_ACTIVE,
            "fcmTokens" to emptyList<String>(),
            "createdAt" to now,
            "updatedAt" to now
        )
        firestore.collection(Constants.COLLECTION_USERS)
            .document(user.uid)
            .set(data)
            .await()
    }

    suspend fun getUser(uid: String): User? {
        val snapshot = firestore.collection(Constants.COLLECTION_USERS)
            .document(uid)
            .get()
            .await()
        return if (snapshot.exists()) snapshot.toObject(User::class.java) else null
    }

    suspend fun createInitialProviderProfile(providerId: String) {
        val now = Timestamp.now()
        val profile = ProviderProfile(
            providerId = providerId,
            isAvailable = false,
            verificationStatus = Constants.VERIFICATION_PENDING,
            createdAt = now,
            updatedAt = now
        )
        firestore.collection(Constants.COLLECTION_PROVIDER_PROFILES)
            .document(providerId)
            .set(profile)
            .await()
    }

    suspend fun getProviderProfile(providerId: String): ProviderProfile? {
        val snapshot = firestore.collection(Constants.COLLECTION_PROVIDER_PROFILES)
            .document(providerId)
            .get()
            .await()
        return if (snapshot.exists()) snapshot.toObject(ProviderProfile::class.java) else null
    }
}
