package com.example.homeservice.data.repository

import com.example.homeservice.data.model.AuthSession
import com.example.homeservice.data.model.User
import com.example.homeservice.data.remote.FirebaseAuthSource
import com.example.homeservice.data.remote.FirestoreUserSource
import com.example.homeservice.utils.Constants
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class AuthRepository(
    private val authSource: FirebaseAuthSource = FirebaseAuthSource(),
    private val userSource: FirestoreUserSource = FirestoreUserSource()
) {
    fun hasLoggedInUser(): Boolean = authSource.currentUser != null

    suspend fun loadCurrentSession(forceRefreshToken: Boolean = true): Result<AuthSession?> {
        return try {
            val firebaseUser = authSource.currentUser ?: return Result.success(null)
            coroutineScope {
                val roleClaimDeferred = async { authSource.getRoleClaim(forceRefresh = forceRefreshToken) }
                val userDeferred = async { userSource.getUser(firebaseUser.uid) }

                val roleClaim = roleClaimDeferred.await()
                val providerProfileDeferred = if (roleClaim == Constants.ROLE_PROVIDER) {
                    async { userSource.getProviderProfile(firebaseUser.uid) }
                } else {
                    null
                }

                val user = userDeferred.await()
                    ?: return@coroutineScope Result.failure(
                        IllegalStateException("Không tìm thấy hồ sơ người dùng trên Firestore.")
                    )

                // Uu tien Custom Claim tu backend. Chi fallback ve Firestore role cho dieu huong UI ban dau.
                val effectiveRole = roleClaim ?: user.role
                val verificationStatus = if (effectiveRole == Constants.ROLE_PROVIDER) {
                    val profile = if (providerProfileDeferred != null) {
                        providerProfileDeferred.await()
                    } else {
                        userSource.getProviderProfile(firebaseUser.uid)
                    }
                    profile?.verificationStatus ?: Constants.VERIFICATION_PENDING
                } else {
                    null
                }

                Result.success(
                    AuthSession(
                        user = user,
                        effectiveRole = effectiveRole,
                        verificationStatus = verificationStatus
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(Exception(mapErrorMessage(e)))
        }
    }

    suspend fun login(email: String, password: String): Result<AuthSession> {
        return try {
            authSource.signIn(email, password)
            // signInWithEmailAndPassword da cap ID token moi nhat, khong can force refresh them 1 luot mang nua.
            val session = loadCurrentSession(forceRefreshToken = false).getOrThrow()
                ?: throw IllegalStateException("Phiên đăng nhập không hợp lệ.")
            Result.success(session)
        } catch (e: Exception) {
            Result.failure(Exception(mapErrorMessage(e)))
        }
    }

    suspend fun register(
        fullName: String,
        email: String,
        phone: String,
        password: String,
        selectedRole: String
    ): Result<AuthSession> {
        // Chan cung: khong bao gio cho phep tu dang ky role ADMIN.
        if (selectedRole != Constants.ROLE_CUSTOMER && selectedRole != Constants.ROLE_PROVIDER) {
            return Result.failure(Exception("Vai trò đăng ký không hợp lệ."))
        }

        return try {
            val firebaseUser = authSource.signUp(email, password)
            val newUser = User(
                uid = firebaseUser.uid,
                email = email.trim(),
                fullName = fullName.trim(),
                phone = phone.trim(),
                role = selectedRole,
                accountStatus = Constants.ACCOUNT_ACTIVE
            )
            userSource.createUser(newUser)

            val verificationStatus = if (selectedRole == Constants.ROLE_PROVIDER) {
                userSource.createInitialProviderProfile(firebaseUser.uid)
                Constants.VERIFICATION_PENDING
            } else {
                null
            }

            Result.success(
                AuthSession(
                    user = newUser,
                    effectiveRole = selectedRole,
                    verificationStatus = verificationStatus
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception(mapErrorMessage(e)))
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        return try {
            authSource.sendPasswordResetEmail(email)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapErrorMessage(e)))
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        return try {
            authSource.changePassword(currentPassword, newPassword)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapErrorMessage(e)))
        }
    }

    fun logout() {
        authSource.signOut()
    }

    private fun mapErrorMessage(e: Exception): String {
        return when (e) {
            is FirebaseAuthInvalidUserException -> "Tài khoản không tồn tại hoặc đã bị vô hiệu hóa."
            is FirebaseAuthInvalidCredentialsException -> "Email hoặc mật khẩu không đúng."
            is FirebaseAuthUserCollisionException -> "Email này đã được đăng ký."
            is FirebaseNetworkException -> "Lỗi kết nối mạng. Vui lòng kiểm tra Internet."
            is FirebaseFirestoreException -> {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    "Không có quyền truy cập dữ liệu (kiểm tra Firestore Security Rules)."
                } else {
                    "Lỗi dữ liệu Firebase: ${e.message ?: "Không xác định"}"
                }
            }
            else -> e.message ?: "Đã xảy ra lỗi. Vui lòng thử lại."
        }
    }
}
