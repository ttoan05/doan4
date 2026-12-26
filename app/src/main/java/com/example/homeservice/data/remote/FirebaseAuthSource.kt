package com.example.homeservice.data.remote

import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.tasks.await

class FirebaseAuthSource(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    suspend fun signIn(email: String, password: String): FirebaseUser {
        val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
        return result.user ?: throw IllegalStateException("Không thể lấy thông tin người dùng.")
    }

    suspend fun signUp(email: String, password: String): FirebaseUser {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        return result.user ?: throw IllegalStateException("Không thể tạo tài khoản.")
    }

    suspend fun sendPasswordResetEmail(email: String) {
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        val user = auth.currentUser ?: throw IllegalStateException("Chưa đăng nhập.")
        val email = user.email ?: throw IllegalStateException("Tài khoản không có email.")
        val credential = EmailAuthProvider.getCredential(email, currentPassword)
        user.reauthenticate(credential).await()
        user.updatePassword(newPassword).await()
    }

    /**
     * Lay role tu Firebase Custom Claims (nguon phan quyen tin cay tu backend).
     */
    suspend fun getRoleClaim(forceRefresh: Boolean = true): String? {
        val user = auth.currentUser ?: return null
        val tokenResult = user.getIdToken(forceRefresh).await()
        return tokenResult.claims["role"] as? String
    }

    fun signOut() {
        auth.signOut()
    }
}
