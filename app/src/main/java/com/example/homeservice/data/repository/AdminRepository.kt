package com.example.homeservice.data.repository

import com.example.homeservice.data.model.AdminDashboardStats
import com.example.homeservice.data.model.AdminLog
import com.example.homeservice.data.model.Booking
import com.example.homeservice.data.model.BookingStatusHistory
import com.example.homeservice.data.model.Category
import com.example.homeservice.data.model.Complaint
import com.example.homeservice.data.model.NotificationItem
import com.example.homeservice.data.model.Promotion
import com.example.homeservice.data.model.ProviderProfile
import com.example.homeservice.data.model.ProviderVerificationItem
import com.example.homeservice.data.model.Report
import com.example.homeservice.data.model.Review
import com.example.homeservice.data.model.ServiceItem
import com.example.homeservice.data.model.User
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.ImageDefaults
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await

class AdminRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun currentUid(): String? = auth.currentUser?.uid

    private suspend fun currentAdminName(): String {
        val uid = currentUid() ?: return "Admin"
        return try {
            val doc = firestore.collection(Constants.COLLECTION_USERS).document(uid).get().await()
            doc.getString("fullName")?.takeIf { it.isNotBlank() } ?: auth.currentUser?.email ?: "Admin"
        } catch (_: Exception) {
            auth.currentUser?.email ?: "Admin"
        }
    }

    private suspend fun writeLog(
        action: String,
        targetType: String,
        targetId: String,
        detail: String
    ) {
        try {
            val uid = currentUid() ?: return
            val ref = firestore.collection(Constants.COLLECTION_ADMIN_LOGS).document()
            val log = AdminLog(
                id = ref.id,
                adminId = uid,
                adminName = currentAdminName(),
                action = action,
                targetType = targetType,
                targetId = targetId,
                detail = detail,
                createdAt = Timestamp.now()
            )
            ref.set(log).await()
        } catch (_: Exception) {
            // Khong lam gian doan thao tac chinh neu ghi log gap loi mang/rule.
        }
    }

    private suspend fun sendNotification(
        recipientId: String,
        type: String,
        title: String,
        body: String,
        targetType: String,
        targetId: String
    ) {
        if (recipientId.isBlank()) return
        try {
            val ref = firestore.collection(Constants.COLLECTION_NOTIFICATIONS).document()
            val item = NotificationItem(
                id = ref.id,
                recipientId = recipientId,
                type = type,
                title = title,
                body = body,
                targetType = targetType,
                targetId = targetId,
                isRead = false,
                createdAt = Timestamp.now()
            )
            ref.set(item).await()
        } catch (_: Exception) {
            // Bo qua neu notification rule chua mo.
        }
    }

    private fun mapError(e: Exception, fallback: String): Exception {
        return when (e) {
            is FirebaseFirestoreException -> {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    Exception("Không có quyền quản trị (kiểm tra Custom Claim ADMIN và Firestore Rules).")
                } else {
                    Exception(e.message ?: fallback)
                }
            }
            else -> Exception(e.message ?: fallback)
        }
    }

    // --- Dashboard ---
    suspend fun getDashboardStats(): Result<AdminDashboardStats> {
        return try {
            val usersSnap = firestore.collection(Constants.COLLECTION_USERS).limit(500).get().await()
            val providersSnap = firestore.collection(Constants.COLLECTION_PROVIDER_PROFILES).limit(500).get().await()
            val servicesSnap = firestore.collection(Constants.COLLECTION_SERVICES).limit(300).get().await()
            val categoriesSnap = firestore.collection(Constants.COLLECTION_CATEGORIES).limit(100).get().await()
            val bookingsSnap = firestore.collection(Constants.COLLECTION_BOOKINGS).limit(500).get().await()
            val complaintsSnap = firestore.collection(Constants.COLLECTION_COMPLAINTS).limit(300).get().await()
            val reportsSnap = firestore.collection(Constants.COLLECTION_REPORTS).limit(300).get().await()

            val users = usersSnap.documents.mapNotNull { it.toObject(User::class.java) }
            val providers = providersSnap.documents.mapNotNull { it.toObject(ProviderProfile::class.java) }
            val services = servicesSnap.documents.mapNotNull { doc ->
                val active = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                doc.toObject(ServiceItem::class.java)?.copy(isActive = active)
            }
            val bookings = bookingsSnap.documents.mapNotNull { it.toObject(Booking::class.java) }
            val complaints = complaintsSnap.documents.mapNotNull { it.toObject(Complaint::class.java) }
            val reports = reportsSnap.documents.mapNotNull { it.toObject(Report::class.java) }

            val completedBookings = bookings.filter { it.status == Constants.BOOKING_COMPLETED }
            val revenue = completedBookings.sumOf { it.estimatedTotal }

            Result.success(
                AdminDashboardStats(
                    totalUsers = users.size,
                    totalCustomers = users.count { it.role == Constants.ROLE_CUSTOMER },
                    totalProviders = users.count { it.role == Constants.ROLE_PROVIDER },
                    pendingProviders = providers.count { it.verificationStatus == Constants.VERIFICATION_PENDING },
                    activeServices = services.count { it.isActive },
                    totalCategories = categoriesSnap.size(),
                    totalBookings = bookings.size,
                    pendingBookings = bookings.count { it.status == Constants.BOOKING_PENDING },
                    activeBookings = bookings.count {
                        it.status == Constants.BOOKING_ACCEPTED || it.status == Constants.BOOKING_IN_PROGRESS
                    },
                    completedBookings = completedBookings.size,
                    openComplaints = complaints.count { it.status == "OPEN" },
                    openReports = reports.count { it.status == "OPEN" },
                    completedRevenue = revenue
                )
            )
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể tải thống kê tổng quan."))
        }
    }

    // --- Users ---
    suspend fun getUsers(roleFilter: String? = null): Result<List<User>> {
        return try {
            val snap = if (roleFilter.isNullOrBlank()) {
                firestore.collection(Constants.COLLECTION_USERS).limit(300).get().await()
            } else {
                firestore.collection(Constants.COLLECTION_USERS)
                    .whereEqualTo("role", roleFilter)
                    .limit(300)
                    .get()
                    .await()
            }
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(User::class.java)?.copy(uid = doc.id)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể tải danh sách người dùng."))
        }
    }

    suspend fun setUserAccountStatus(targetUid: String, newStatus: String, reason: String): Result<Unit> {
        return try {
            if (targetUid == currentUid()) {
                return Result.failure(Exception("Không thể tự khóa tài khoản Admin đang đăng nhập."))
            }
            firestore.collection(Constants.COLLECTION_USERS).document(targetUid)
                .update(
                    mapOf(
                        "accountStatus" to newStatus,
                        "updatedAt" to Timestamp.now()
                    )
                ).await()

            val action = if (newStatus == Constants.ACCOUNT_LOCKED) "LOCK_USER" else "UNLOCK_USER"
            val label = if (newStatus == Constants.ACCOUNT_LOCKED) "Khóa tài khoản" else "Mở khóa tài khoản"
            writeLog(
                action = action,
                targetType = "USER",
                targetId = targetUid,
                detail = "$label. Ghi chú: ${reason.ifBlank { "Không có" }}"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể cập nhật trạng thái tài khoản."))
        }
    }

    // --- Provider Verification ---
    suspend fun getProviderVerifications(statusFilter: String? = null): Result<List<ProviderVerificationItem>> {
        return try {
            val snap = if (statusFilter.isNullOrBlank()) {
                firestore.collection(Constants.COLLECTION_PROVIDER_PROFILES).limit(300).get().await()
            } else {
                firestore.collection(Constants.COLLECTION_PROVIDER_PROFILES)
                    .whereEqualTo("verificationStatus", statusFilter)
                    .limit(300)
                    .get()
                    .await()
            }

            val profiles = snap.documents.mapNotNull { doc ->
                doc.toObject(ProviderProfile::class.java)?.copy(providerId = doc.id)
            }

            val items = profiles.map { profile ->
                val userDoc = try {
                    firestore.collection(Constants.COLLECTION_USERS).document(profile.providerId).get().await()
                } catch (_: Exception) {
                    null
                }
                val user = userDoc?.toObject(User::class.java)?.copy(uid = userDoc.id)
                ProviderVerificationItem(profile = profile, user = user)
            }.sortedWith(
                compareBy<ProviderVerificationItem> {
                    when (it.profile.verificationStatus) {
                        Constants.VERIFICATION_PENDING -> 0
                        Constants.VERIFICATION_REJECTED -> 1
                        else -> 2
                    }
                }.thenByDescending { it.profile.updatedAt?.seconds ?: 0L }
            )

            Result.success(items)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể tải danh sách hồ sơ thợ."))
        }
    }

    suspend fun reviewProviderVerification(
        providerId: String,
        decision: String,
        adminNote: String
    ): Result<Unit> {
        return try {
            val now = Timestamp.now()
            val cleanNote = adminNote.trim()
            firestore.collection(Constants.COLLECTION_PROVIDER_PROFILES)
                .document(providerId)
                .update(
                    mapOf(
                        "verificationStatus" to decision,
                        "adminNote" to cleanNote,
                        "updatedAt" to now
                    )
                ).await()

            val approved = decision == Constants.VERIFICATION_APPROVED
            writeLog(
                action = if (approved) "APPROVE_PROVIDER" else "REJECT_PROVIDER",
                targetType = "PROVIDER",
                targetId = providerId,
                detail = if (approved) {
                    "Đã duyệt hồ sơ thợ. Ghi chú: ${cleanNote.ifBlank { "Đủ điều kiện" }}"
                } else {
                    "Đã từ chối hồ sơ thợ. Lý do: ${cleanNote.ifBlank { "Chưa đạt yêu cầu" }}"
                }
            )
            sendNotification(
                recipientId = providerId,
                type = "VERIFICATION",
                title = if (approved) "Hồ sơ thợ đã được duyệt" else "Hồ sơ thợ chưa được duyệt",
                body = if (approved) {
                    "Chúc mừng! Bạn đã có thể bắt đầu nhận đơn trên HomeService."
                } else {
                    "Hồ sơ bị từ chối. Lý do: ${cleanNote.ifBlank { "Vui lòng cập nhật lại thông tin." }}"
                },
                targetType = "PROVIDER_PROFILE",
                targetId = providerId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể cập nhật trạng thái duyệt hồ sơ."))
        }
    }

    // --- Categories ---
    suspend fun getAllCategories(): Result<List<Category>> {
        return try {
            val snap = firestore.collection(Constants.COLLECTION_CATEGORIES).limit(100).get().await()
            val list = snap.documents.mapNotNull { doc ->
                val isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                doc.toObject(Category::class.java)?.copy(id = doc.id, isActive = isActive)
            }.sortedBy { it.order }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể tải danh mục."))
        }
    }

    suspend fun saveCategory(category: Category): Result<Unit> {
        return try {
            val col = firestore.collection(Constants.COLLECTION_CATEGORIES)
            val isNew = category.id.isBlank()
            val ref = if (isNew) col.document() else col.document(category.id)
            val data = category.copy(
                id = ref.id,
                name = category.name.trim(),
                description = category.description.trim(),
                createdAt = category.createdAt ?: Timestamp.now()
            )
            ref.set(data).await()
            writeLog(
                action = if (isNew) "CREATE_CATEGORY" else "UPDATE_CATEGORY",
                targetType = "CATEGORY",
                targetId = ref.id,
                detail = "${if (isNew) "Tạo" else "Cập nhật"} danh mục: ${data.name}"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể lưu danh mục."))
        }
    }

    suspend fun toggleCategoryActive(categoryId: String, name: String, isActive: Boolean): Result<Unit> {
        return try {
            firestore.collection(Constants.COLLECTION_CATEGORIES).document(categoryId)
                .update("isActive", isActive).await()
            writeLog(
                action = "TOGGLE_CATEGORY",
                targetType = "CATEGORY",
                targetId = categoryId,
                detail = "${if (isActive) "Bật" else "Ẩn"} danh mục: $name"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể cập nhật danh mục."))
        }
    }

    suspend fun deleteCategory(categoryId: String, name: String): Result<Unit> {
        return try {
            firestore.collection(Constants.COLLECTION_CATEGORIES).document(categoryId).delete().await()
            writeLog("DELETE_CATEGORY", "CATEGORY", categoryId, "Xóa danh mục: $name")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể xóa danh mục."))
        }
    }

    suspend fun countServicesInCategory(categoryId: String): Result<Int> {
        return try {
            val snap = firestore.collection(Constants.COLLECTION_SERVICES)
                .whereEqualTo("categoryId", categoryId)
                .get()
                .await()
            Result.success(snap.size())
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể kiểm tra dịch vụ thuộc danh mục."))
        }
    }

    // --- Services ---
    suspend fun getAllServices(categoryId: String? = null): Result<List<ServiceItem>> {
        return try {
            val snap = if (categoryId.isNullOrBlank()) {
                firestore.collection(Constants.COLLECTION_SERVICES).limit(200).get().await()
            } else {
                firestore.collection(Constants.COLLECTION_SERVICES)
                    .whereEqualTo("categoryId", categoryId)
                    .limit(200)
                    .get()
                    .await()
            }
            val list = snap.documents.mapNotNull { doc ->
                val isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                val isFeatured = doc.getBoolean("isFeatured") ?: doc.getBoolean("featured") ?: false
                doc.toObject(ServiceItem::class.java)?.copy(
                    id = doc.id,
                    isActive = isActive,
                    isFeatured = isFeatured
                )
            }.sortedBy { it.name.lowercase() }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể tải danh sách dịch vụ."))
        }
    }

    suspend fun saveService(service: ServiceItem): Result<Unit> {
        return try {
            val col = firestore.collection(Constants.COLLECTION_SERVICES)
            val isNew = service.id.isBlank()
            val ref = if (isNew) col.document() else col.document(service.id)
            val now = Timestamp.now()
            val data = service.copy(
                id = ref.id,
                name = service.name.trim(),
                description = service.description.trim(),
                createdAt = service.createdAt ?: now,
                updatedAt = now
            )
            ref.set(data).await()
            writeLog(
                action = if (isNew) "CREATE_SERVICE" else "UPDATE_SERVICE",
                targetType = "SERVICE",
                targetId = ref.id,
                detail = "${if (isNew) "Tạo" else "Cập nhật"} dịch vụ: ${data.name}"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể lưu dịch vụ."))
        }
    }

    suspend fun toggleServiceActive(serviceId: String, name: String, isActive: Boolean): Result<Unit> {
        return try {
            firestore.collection(Constants.COLLECTION_SERVICES).document(serviceId)
                .update(mapOf("isActive" to isActive, "updatedAt" to Timestamp.now())).await()
            writeLog(
                action = "TOGGLE_SERVICE",
                targetType = "SERVICE",
                targetId = serviceId,
                detail = "${if (isActive) "Bật" else "Ẩn"} dịch vụ: $name"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể cập nhật dịch vụ."))
        }
    }

    suspend fun deleteService(serviceId: String, name: String): Result<Unit> {
        return try {
            firestore.collection(Constants.COLLECTION_SERVICES).document(serviceId).delete().await()
            writeLog("DELETE_SERVICE", "SERVICE", serviceId, "Xóa dịch vụ: $name")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể xóa dịch vụ."))
        }
    }

    suspend fun seedSampleCatalog(): Result<Pair<Int, Int>> {
        return try {
            val catCol = firestore.collection(Constants.COLLECTION_CATEGORIES)
            val svcCol = firestore.collection(Constants.COLLECTION_SERVICES)

            val existingCats = catCol.limit(200).get().await().documents.mapNotNull { doc ->
                doc.toObject(Category::class.java)?.copy(id = doc.id)
            }
            val existingSvcs = svcCol.limit(300).get().await().documents.mapNotNull { doc ->
                doc.toObject(ServiceItem::class.java)?.copy(id = doc.id)
            }

            val catByName = existingCats.associateBy { it.name.trim().lowercase() }.toMutableMap()
            val svcByName = existingSvcs.associateBy { it.name.trim().lowercase() }.toMutableMap()

            val sampleCategories = listOf(
                Triple("Điện lạnh", "Vệ sinh, bơm gas, tháo lắp và sửa chữa máy lạnh tại nhà.", 1),
                Triple("Vệ sinh nhà cửa", "Dọn dẹp nhà ở theo giờ, sau xây dựng và lau kính.", 2),
                Triple("Giặt nệm & Sofa", "Hút bụi sâu, giặt hơi nước và khử khuẩn nệm, sofa, thảm.", 3),
                Triple("Vệ sinh bếp", "Tẩy dầu mỡ bếp nấu, máy hút mùi và thiết bị nhà bếp.", 4),
                Triple("Điện dân dụng", "Sửa chập điện, thay ổ cắm, lắp đèn LED và kiểm tra aptomat.", 5),
                Triple("Ống nước", "Sửa rò rỉ vòi sen, đường ống và thông tắc thiết bị vệ sinh.", 6),
                Triple("Gia dụng", "Bảo dưỡng máy giặt, sửa tủ lạnh và thiết bị gia đình.", 7),
                Triple("Sửa chữa nhà", "Khoan lắp kệ, tivi, tranh ảnh và sửa khóa cửa tại nhà.", 8)
            )

            data class SampleService(
                val categoryName: String,
                val name: String,
                val description: String,
                val price: Double,
                val featured: Boolean = false
            )

            val sampleServices = listOf(
                SampleService("Điện lạnh", "Vệ sinh máy lạnh treo tường", "Xịt rửa dàn nóng/dàn lạnh, thông đường ống thoát nước và kiểm tra hoạt động.", 180_000.0, true),
                SampleService("Điện lạnh", "Bơm gas máy lạnh (R32 / R410A)", "Kiểm tra áp suất, dò rò rỉ cơ bản và bổ sung gas chuẩn hãng.", 350_000.0, false),
                SampleService("Điện lạnh", "Sửa máy lạnh không lạnh / chảy nước", "Kiểm tra lỗi kỹ thuật, xử lý chảy nước máng thoát và tư vấn thay thế linh kiện.", 250_000.0, false),
                SampleService("Điện lạnh", "Tháo lắp / di dời máy lạnh", "Tháo dỡ an toàn, thu hồi gas, lắp đặt vị trí mới và kiểm tra kín gas.", 450_000.0, false),
                SampleService("Vệ sinh nhà cửa", "Tổng vệ sinh nhà ở theo giờ", "Lau dọn phòng khách, phòng ngủ, bếp và nhà vệ sinh sạch sẽ theo yêu cầu.", 95_000.0, true),
                SampleService("Vệ sinh nhà cửa", "Vệ sinh căn hộ sau xây dựng", "Tẩy sơn, bụi mịn, lau sạch sàn, cửa kính và nội thất bàn giao mới.", 650_000.0, false),
                SampleService("Vệ sinh nhà cửa", "Vệ sinh kính & cửa ban công", "Lau sạch cửa kính lùa, khung nhôm và lan can ban công sáng bóng.", 200_000.0, false),
                SampleService("Giặt nệm & Sofa", "Giặt nệm / sofa tại nhà", "Hút bụi sâu, phun dung dịch khử khuẩn và hút nước chuyên dụng làm khô nhanh.", 320_000.0, true),
                SampleService("Giặt nệm & Sofa", "Giặt thảm & rèm cửa tận nơi", "Làm sạch vết bẩn, khử mùi ẩm mốc cho thảm trải sàn và rèm cửa.", 260_000.0, false),
                SampleService("Vệ sinh bếp", "Vệ sinh bếp & máy hút mùi", "Tẩy dầu mỡ lâu ngày ở lưới lọc, mặt bếp và khu vực nấu ăn.", 220_000.0, true),
                SampleService("Vệ sinh bếp", "Tẩy rửa lò nướng, lò vi sóng", "Làm sạch cặn thức ăn, khử mùi và vệ sinh khay nướng an toàn.", 160_000.0, false),
                SampleService("Điện dân dụng", "Sửa chữa điện dân dụng / chập điện", "Khắc phục mất điện cục bộ, thay công tắc, ổ cắm, aptomat an toàn.", 200_000.0, true),
                SampleService("Điện dân dụng", "Lắp đèn LED, quạt trần & ổ cắm", "Đấu nối gọn gàng, kiểm tra dòng điện và đảm bảo an toàn sử dụng.", 150_000.0, false),
                SampleService("Điện dân dụng", "Kiểm tra an toàn tủ điện / aptomat", "Đo tải, siết lại đầu nối và tư vấn chống giật cho hệ thống điện gia đình.", 180_000.0, false),
                SampleService("Ống nước", "Sửa rò rỉ ống nước, vòi sen", "Thay gioăng, sửa vòi rửa chén, vòi sen và xử lý rò rỉ đường ống âm/nổi.", 180_000.0, true),
                SampleService("Ống nước", "Thông tắc bồn cầu / chậu rửa", "Xử lý nghẹt cống, chậu rửa bát và bồn cầu bằng dụng cụ chuyên dụng.", 250_000.0, false),
                SampleService("Gia dụng", "Vệ sinh & bảo dưỡng máy giặt", "Tháo lồng giặt, xịt rửa cặn bẩn, khử mùi và kiểm tra dây curoa.", 280_000.0, true),
                SampleService("Gia dụng", "Sửa tủ lạnh không đông / kêu to", "Kiểm tra quạt gió, cảm biến nhiệt, ron cửa và tư vấn sửa chữa tận nơi.", 300_000.0, false),
                SampleService("Sửa chữa nhà", "Khoan lắp kệ, tivi, tranh ảnh", "Đo đạc cân bằng, khoan tường chắc chắn và dọn bụi sau khi lắp đặt.", 150_000.0, false),
                SampleService("Sửa chữa nhà", "Sửa khóa cửa, bản lề & tay nắm", "Căn chỉnh cửa xệ, thay ổ khóa và tra dầu bản lề vận hành êm.", 170_000.0, false)
            )

            val now = Timestamp.now()
            val batch = firestore.batch()
            var addedCats = 0
            var addedSvcs = 0
            var updatedImgs = 0

            sampleCategories.forEach { (name, desc, order) ->
                val key = name.trim().lowercase()
                val existing = catByName[key]
                val iconUrl = ImageDefaults.categoryUrl(name)
                if (existing == null) {
                    val ref = catCol.document()
                    val cat = Category(
                        id = ref.id,
                        name = name,
                        description = desc,
                        iconUrl = iconUrl,
                        isActive = true,
                        order = order,
                        createdAt = now
                    )
                    batch.set(ref, cat)
                    catByName[key] = cat
                    addedCats++
                } else if (existing.iconUrl.isBlank()) {
                    batch.update(catCol.document(existing.id), "iconUrl", iconUrl)
                    updatedImgs++
                }
            }

            sampleServices.forEach { svc ->
                val svcKey = svc.name.trim().lowercase()
                val existing = svcByName[svcKey]
                val imageUrl = ImageDefaults.serviceUrl(svc.name, svc.categoryName)
                val parentCat = catByName[svc.categoryName.trim().lowercase()]
                if (existing == null && parentCat != null) {
                    val ref = svcCol.document()
                    val item = ServiceItem(
                        id = ref.id,
                        categoryId = parentCat.id,
                        categoryName = parentCat.name,
                        name = svc.name,
                        description = svc.description,
                        basePrice = svc.price,
                        imageUrl = imageUrl,
                        isFeatured = svc.featured,
                        isActive = true,
                        createdAt = now,
                        updatedAt = now
                    )
                    batch.set(ref, item)
                    svcByName[svcKey] = item
                    addedSvcs++
                } else if (existing != null && existing.imageUrl.isBlank()) {
                    batch.update(
                        svcCol.document(existing.id),
                        mapOf("imageUrl" to imageUrl, "updatedAt" to now)
                    )
                    updatedImgs++
                }
            }

            if (addedCats > 0 || addedSvcs > 0 || updatedImgs > 0) {
                batch.commit().await()
                writeLog(
                    action = "SEED_CATALOG",
                    targetType = "CATALOG",
                    targetId = "sample",
                    detail = "Thêm $addedCats danh mục, $addedSvcs dịch vụ và gắn $updatedImgs ảnh Cloudinary"
                )
            }

            Result.success(addedCats to addedSvcs)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể thêm dữ liệu mẫu vào Firestore."))
        }
    }

    // --- Bookings ---
    suspend fun getAllBookings(statusFilter: String? = null): Result<List<Booking>> {
        return try {
            val snap = if (statusFilter.isNullOrBlank()) {
                firestore.collection(Constants.COLLECTION_BOOKINGS).limit(300).get().await()
            } else {
                firestore.collection(Constants.COLLECTION_BOOKINGS)
                    .whereEqualTo("status", statusFilter)
                    .limit(300)
                    .get()
                    .await()
            }
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(Booking::class.java)?.copy(id = doc.id)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể tải danh sách đơn đặt."))
        }
    }

    suspend fun getBookingHistory(bookingId: String): Result<List<BookingStatusHistory>> {
        return try {
            val snap = firestore.collection(Constants.COLLECTION_BOOKING_STATUS_HISTORY)
                .whereEqualTo("bookingId", bookingId)
                .limit(50)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(BookingStatusHistory::class.java)?.copy(id = doc.id)
            }.sortedBy { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể tải lịch sử đơn."))
        }
    }

    suspend fun adminCancelBooking(booking: Booking, reason: String): Result<Unit> {
        return try {
            val uid = currentUid() ?: return Result.failure(Exception("Chưa đăng nhập."))
            val bookingRef = firestore.collection(Constants.COLLECTION_BOOKINGS).document(booking.id)
            val historyRef = firestore.collection(Constants.COLLECTION_BOOKING_STATUS_HISTORY).document()
            val now = Timestamp.now()
            val cleanReason = reason.trim().ifBlank { "Admin hủy đơn." }

            firestore.runTransaction { tx ->
                val snap = tx.get(bookingRef)
                val current = snap.toObject(Booking::class.java)
                    ?: throw IllegalStateException("Đơn không tồn tại.")
                if (current.status == Constants.BOOKING_COMPLETED || current.status == Constants.BOOKING_CANCELLED) {
                    throw IllegalStateException("Không thể hủy đơn đã hoàn thành hoặc đã hủy.")
                }
                tx.update(
                    bookingRef,
                    mapOf(
                        "status" to Constants.BOOKING_CANCELLED,
                        "cancelReason" to "[Admin] $cleanReason",
                        "updatedAt" to now
                    )
                )
                tx.set(
                    historyRef,
                    BookingStatusHistory(
                        id = historyRef.id,
                        bookingId = booking.id,
                        fromStatus = current.status,
                        toStatus = Constants.BOOKING_CANCELLED,
                        changedBy = uid,
                        changedByRole = Constants.ROLE_ADMIN,
                        note = cleanReason,
                        createdAt = now
                    )
                )
            }.await()

            writeLog("CANCEL_BOOKING", "BOOKING", booking.id, "Admin hủy đơn ${booking.serviceName}. Lý do: $cleanReason")
            sendNotification(
                recipientId = booking.customerId,
                type = "BOOKING_CANCELLED",
                title = "Đơn đặt đã bị hủy bởi Admin",
                body = "Đơn \"${booking.serviceName}\" đã bị hủy. Lý do: $cleanReason",
                targetType = "BOOKING",
                targetId = booking.id
            )
            booking.providerId?.let { pid ->
                sendNotification(
                    recipientId = pid,
                    type = "BOOKING_CANCELLED",
                    title = "Đơn đặt đã bị hủy bởi Admin",
                    body = "Đơn \"${booking.serviceName}\" đã bị hủy. Lý do: $cleanReason",
                    targetType = "BOOKING",
                    targetId = booking.id
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể hủy đơn."))
        }
    }

    // --- Promotions ---
    suspend fun getAllPromotions(): Result<List<Promotion>> {
        return try {
            val snap = firestore.collection(Constants.COLLECTION_PROMOTIONS).limit(100).get().await()
            val list = snap.documents.mapNotNull { doc ->
                val isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
                doc.toObject(Promotion::class.java)?.copy(id = doc.id, isActive = isActive)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể tải danh sách khuyến mãi."))
        }
    }

    suspend fun savePromotion(promotion: Promotion): Result<Unit> {
        return try {
            val col = firestore.collection(Constants.COLLECTION_PROMOTIONS)
            val isNew = promotion.id.isBlank()
            val ref = if (isNew) col.document() else col.document(promotion.id)
            val data = promotion.copy(
                id = ref.id,
                code = promotion.code.trim().uppercase(),
                title = promotion.title.trim(),
                description = promotion.description.trim(),
                createdAt = promotion.createdAt ?: Timestamp.now()
            )
            ref.set(data).await()
            writeLog(
                action = if (isNew) "CREATE_PROMOTION" else "UPDATE_PROMOTION",
                targetType = "PROMOTION",
                targetId = ref.id,
                detail = "${if (isNew) "Tạo" else "Cập nhật"} mã ${data.code}"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể lưu khuyến mãi."))
        }
    }

    suspend fun togglePromotionActive(promoId: String, code: String, isActive: Boolean): Result<Unit> {
        return try {
            firestore.collection(Constants.COLLECTION_PROMOTIONS).document(promoId)
                .update("isActive", isActive).await()
            writeLog(
                action = "TOGGLE_PROMOTION",
                targetType = "PROMOTION",
                targetId = promoId,
                detail = "${if (isActive) "Bật" else "Tắt"} mã khuyến mãi $code"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể cập nhật mã khuyến mãi."))
        }
    }

    suspend fun deletePromotion(promoId: String, code: String): Result<Unit> {
        return try {
            firestore.collection(Constants.COLLECTION_PROMOTIONS).document(promoId).delete().await()
            writeLog("DELETE_PROMOTION", "PROMOTION", promoId, "Xóa mã khuyến mãi $code")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể xóa mã khuyến mãi."))
        }
    }

    // --- Complaints ---
    suspend fun getComplaints(statusFilter: String? = null): Result<List<Complaint>> {
        return try {
            val snap = if (statusFilter.isNullOrBlank()) {
                firestore.collection(Constants.COLLECTION_COMPLAINTS).limit(200).get().await()
            } else {
                firestore.collection(Constants.COLLECTION_COMPLAINTS)
                    .whereEqualTo("status", statusFilter)
                    .limit(200)
                    .get()
                    .await()
            }
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(Complaint::class.java)?.copy(id = doc.id)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể tải danh sách khiếu nại."))
        }
    }

    suspend fun resolveComplaint(complaint: Complaint, status: String, resolution: String): Result<Unit> {
        return try {
            val cleanRes = resolution.trim()
            firestore.collection(Constants.COLLECTION_COMPLAINTS).document(complaint.id)
                .update(
                    mapOf(
                        "status" to status,
                        "resolution" to cleanRes
                    )
                ).await()
            writeLog(
                action = "RESOLVE_COMPLAINT",
                targetType = "COMPLAINT",
                targetId = complaint.id,
                detail = "Xử lý khiếu nại -> $status. Kết quả: ${cleanRes.ifBlank { "Không có" }}"
            )
            sendNotification(
                recipientId = complaint.customerId,
                type = "COMPLAINT_UPDATE",
                title = "Khiếu nại của bạn đã được xử lý",
                body = "Trạng thái: $status. ${cleanRes.ifBlank { "Cảm ơn bạn đã phản hồi." }}",
                targetType = "COMPLAINT",
                targetId = complaint.id
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể cập nhật khiếu nại."))
        }
    }

    // --- Reports ---
    suspend fun getReports(statusFilter: String? = null): Result<List<Report>> {
        return try {
            val snap = if (statusFilter.isNullOrBlank()) {
                firestore.collection(Constants.COLLECTION_REPORTS).limit(200).get().await()
            } else {
                firestore.collection(Constants.COLLECTION_REPORTS)
                    .whereEqualTo("status", statusFilter)
                    .limit(200)
                    .get()
                    .await()
            }
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(Report::class.java)?.copy(id = doc.id)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể tải danh sách báo cáo."))
        }
    }

    suspend fun resolveReport(report: Report, status: String, adminNote: String): Result<Unit> {
        return try {
            val cleanNote = adminNote.trim()
            firestore.collection(Constants.COLLECTION_REPORTS).document(report.id)
                .update(
                    mapOf(
                        "status" to status,
                        "adminNote" to cleanNote
                    )
                ).await()
            writeLog(
                action = "RESOLVE_REPORT",
                targetType = "REPORT",
                targetId = report.id,
                detail = "Xử lý báo cáo -> $status. Ghi chú: ${cleanNote.ifBlank { "Không có" }}"
            )
            sendNotification(
                recipientId = report.reporterId,
                type = "REPORT_UPDATE",
                title = "Báo cáo vi phạm đã được xử lý",
                body = "Trạng thái: $status. ${cleanNote.ifBlank { "Cảm ơn bạn đã báo cáo." }}",
                targetType = "REPORT",
                targetId = report.id
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể cập nhật báo cáo."))
        }
    }

    // --- Reviews ---
    suspend fun getAllReviews(): Result<List<Review>> {
        return try {
            val snap = firestore.collection(Constants.COLLECTION_REVIEWS).limit(200).get().await()
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(Review::class.java)?.copy(id = doc.id)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể tải danh sách đánh giá."))
        }
    }

    suspend fun deleteReview(review: Review): Result<Unit> {
        return try {
            firestore.collection(Constants.COLLECTION_REVIEWS).document(review.id).delete().await()
            recalculateProviderRating(review.providerId)
            writeLog(
                action = "DELETE_REVIEW",
                targetType = "REVIEW",
                targetId = review.id,
                detail = "Xóa đánh giá của ${review.customerName} (${review.rating}★) - ${review.serviceName}"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể xóa đánh giá."))
        }
    }

    private suspend fun recalculateProviderRating(providerId: String) {
        if (providerId.isBlank()) return
        try {
            val snap = firestore.collection(Constants.COLLECTION_REVIEWS)
                .whereEqualTo("providerId", providerId)
                .get()
                .await()
            val ratings = snap.documents.mapNotNull { it.getLong("rating")?.toInt() }
            val count = ratings.size
            val avg = if (count == 0) 0.0 else ratings.average()
            firestore.collection(Constants.COLLECTION_PROVIDER_PROFILES)
                .document(providerId)
                .update(
                    mapOf(
                        "ratingAvg" to avg,
                        "ratingCount" to count,
                        "updatedAt" to Timestamp.now()
                    )
                )
                .await()
        } catch (_: Exception) {
            // shortcut: bo qua neu Firestore Rules chua mo quyen ghi rating cho ADMIN, chuyen sang Cloud Function khi deploy production.
        }
    }

    // --- Admin Logs ---
    suspend fun getAdminLogs(): Result<List<AdminLog>> {
        return try {
            val snap = firestore.collection(Constants.COLLECTION_ADMIN_LOGS).limit(200).get().await()
            val list = snap.documents.mapNotNull { doc ->
                doc.toObject(AdminLog::class.java)?.copy(id = doc.id)
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(mapError(e, "Không thể tải nhật ký Admin."))
        }
    }
}
