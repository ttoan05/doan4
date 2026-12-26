package com.example.homeservice.data.repository

import com.example.homeservice.data.model.Booking
import com.example.homeservice.data.model.Conversation
import com.example.homeservice.data.model.Message
import com.example.homeservice.utils.Constants
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ChatRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun currentUid(): String? = auth.currentUser?.uid

    suspend fun getMyConversations(): Result<List<Conversation>> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val snap = firestore.collection(Constants.COLLECTION_CONVERSATIONS)
                .whereArrayContains("participantIds", uid)
                .limit(50)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(Conversation::class.java)?.copy(id = doc.id)
            }.sortedByDescending { it.lastMessageAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể tải danh sách hội thoại."))
        }
    }

    suspend fun getOrCreateConversationForBooking(booking: Booking): Result<Conversation> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val providerId = booking.providerId
                ?: return Result.failure(Exception("Chưa có thợ nhận đơn để nhắn tin."))
            if (uid != booking.customerId && uid != providerId) {
                return Result.failure(Exception("Bạn không thuộc hội thoại này."))
            }

            // Dung bookingId lam documentId cua conversation de moi don chi co 1 hoi thoai duy nhat.
            val convRef = firestore.collection(Constants.COLLECTION_CONVERSATIONS).document(booking.id)
            val snap = convRef.get().await()
            if (snap.exists()) {
                val conv = snap.toObject(Conversation::class.java)?.copy(id = snap.id)
                    ?: return Result.failure(Exception("Không thể đọc hội thoại."))
                return Result.success(conv)
            }

            val now = Timestamp.now()
            val conversation = Conversation(
                id = booking.id,
                bookingId = booking.id,
                participantIds = listOf(booking.customerId, providerId),
                lastMessage = "",
                lastMessageAt = now,
                updatedAt = now
            )
            convRef.set(conversation).await()
            Result.success(conversation)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Không thể mở hội thoại."))
        }
    }

    fun observeMessages(conversationId: String): Flow<Result<List<Message>>> = callbackFlow {
        val reg = firestore.collection(Constants.COLLECTION_CONVERSATIONS)
            .document(conversationId)
            .collection(Constants.COLLECTION_MESSAGES)
            .limit(100)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    trySend(Result.failure(Exception(error.message ?: "Lỗi tải tin nhắn.")))
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(Message::class.java)?.copy(id = doc.id)
                }?.sortedBy { it.createdAt?.seconds ?: 0L } ?: emptyList()
                trySend(Result.success(list))
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendMessage(conversationId: String, text: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val content = text.trim()
            if (content.isEmpty()) return Result.failure(Exception("Nội dung tin nhắn không được rỗng."))

            val now = Timestamp.now()
            val convRef = firestore.collection(Constants.COLLECTION_CONVERSATIONS).document(conversationId)
            val msgRef = convRef.collection(Constants.COLLECTION_MESSAGES).document()

            val msg = Message(
                id = msgRef.id,
                conversationId = conversationId,
                senderId = uid,
                text = content,
                isRead = false,
                createdAt = now
            )

            val batch = firestore.batch()
            batch.set(msgRef, msg)
            batch.update(
                convRef,
                mapOf(
                    "lastMessage" to content,
                    "lastMessageAt" to now,
                    "updatedAt" to now
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Gửi tin nhắn thất bại."))
        }
    }
}
