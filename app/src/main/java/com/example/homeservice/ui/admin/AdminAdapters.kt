package com.example.homeservice.ui.admin

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.homeservice.R
import com.example.homeservice.data.model.AdminLog
import com.example.homeservice.data.model.Booking
import com.example.homeservice.data.model.Category
import com.example.homeservice.data.model.Complaint
import com.example.homeservice.data.model.Promotion
import com.example.homeservice.data.model.ProviderVerificationItem
import com.example.homeservice.data.model.Report
import com.example.homeservice.data.model.Review
import com.example.homeservice.data.model.ServiceItem
import com.example.homeservice.data.model.User
import com.example.homeservice.databinding.ItemAdminBookingBinding
import com.example.homeservice.databinding.ItemAdminCatalogBinding
import com.example.homeservice.databinding.ItemAdminLogBinding
import com.example.homeservice.databinding.ItemAdminPromotionBinding
import com.example.homeservice.databinding.ItemAdminProviderBinding
import com.example.homeservice.databinding.ItemAdminReviewBinding
import com.example.homeservice.databinding.ItemAdminSupportBinding
import com.example.homeservice.databinding.ItemAdminUserBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.ImageDefaults
import com.example.homeservice.utils.ImageLoader

class AdminProviderAdapter(
    private val onApprove: (ProviderVerificationItem) -> Unit,
    private val onReject: (ProviderVerificationItem) -> Unit
) : RecyclerView.Adapter<AdminProviderAdapter.VH>() {

    private var items: List<ProviderVerificationItem> = emptyList()

    fun submitList(list: List<ProviderVerificationItem>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAdminProviderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemAdminProviderBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: ProviderVerificationItem) {
            val ctx = b.root.context
            val name = item.user?.fullName?.ifBlank { "Thợ (chưa cập nhật tên)" } ?: item.profile.providerId
            val email = item.user?.email.orEmpty()
            val phone = item.user?.phone.orEmpty()
            b.tvProviderName.text = name
            b.tvAvatarInitial.text = name.trim().firstOrNull()?.uppercase() ?: "T"
            ImageLoader.load(
                imageView = b.ivAvatar,
                url = item.user?.avatarUrl,
                fallbackRes = null,
                maxSizePx = 200,
                fallbackView = b.tvAvatarInitial
            )
            b.tvContact.text = listOf(email, phone).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Chưa có liên hệ" }
            b.tvBio.text = item.profile.bio.ifBlank { "Chưa có mô tả kinh nghiệm." }
            b.tvSkills.text = if (item.profile.skills.isNotEmpty()) {
                "Kỹ năng: ${item.profile.skills.joinToString(", ")}"
            } else {
                "Chưa khai báo kỹ năng"
            }

            if (item.profile.adminNote.isNotBlank()) {
                b.tvAdminNote.visibility = View.VISIBLE
                b.tvAdminNote.text = "Ghi chú Admin: ${item.profile.adminNote}"
            } else {
                b.tvAdminNote.visibility = View.GONE
            }

            val (label, bg, fg) = when (item.profile.verificationStatus) {
                Constants.VERIFICATION_APPROVED -> Triple("Đã duyệt", R.color.status_completed_bg, R.color.status_completed_fg)
                Constants.VERIFICATION_REJECTED -> Triple("Từ chối", R.color.status_cancelled_bg, R.color.status_cancelled_fg)
                else -> Triple("Chờ duyệt", R.color.status_pending_bg, R.color.status_pending_fg)
            }
            b.tvVerificationStatus.text = label
            b.tvVerificationStatus.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, bg))
            b.tvVerificationStatus.setTextColor(ContextCompat.getColor(ctx, fg))

            b.btnApprove.isEnabled = item.profile.verificationStatus != Constants.VERIFICATION_APPROVED
            b.btnReject.isEnabled = item.profile.verificationStatus != Constants.VERIFICATION_REJECTED
            b.btnApprove.setOnClickListener { onApprove(item) }
            b.btnReject.setOnClickListener { onReject(item) }
        }
    }
}

class AdminUserAdapter(
    private val currentAdminUid: String?,
    private val onToggleLock: (User) -> Unit
) : RecyclerView.Adapter<AdminUserAdapter.VH>() {

    private var items: List<User> = emptyList()

    fun submitList(list: List<User>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAdminUserBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemAdminUserBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(user: User) {
            val ctx = b.root.context
            val displayName = user.fullName.ifBlank { "(Chưa đặt tên)" }
            b.tvFullName.text = displayName
            b.tvAvatarInitial.text = user.fullName.trim().firstOrNull()?.uppercase()
                ?: user.email.trim().firstOrNull()?.uppercase() ?: "U"
            ImageLoader.load(
                imageView = b.ivAvatar,
                url = user.avatarUrl,
                fallbackRes = null,
                maxSizePx = 200,
                fallbackView = b.tvAvatarInitial
            )
            b.tvEmail.text = user.email
            b.tvPhone.text = user.phone.ifBlank { "Chưa có SĐT" }
            b.tvRoleBadge.text = when (user.role) {
                Constants.ROLE_ADMIN -> "ADMIN"
                Constants.ROLE_PROVIDER -> "THỢ"
                else -> "KHÁCH HÀNG"
            }

            val isLocked = user.accountStatus == Constants.ACCOUNT_LOCKED
            if (isLocked) {
                b.tvAccountStatus.text = "Đã khóa"
                b.tvAccountStatus.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_cancelled_bg))
                b.tvAccountStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_cancelled_fg))
                b.btnToggleLock.text = "Mở khóa"
                b.btnToggleLock.setTextColor(ContextCompat.getColor(ctx, R.color.secondary_dark))
                b.btnToggleLock.strokeColor = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.secondary_dark))
            } else {
                b.tvAccountStatus.text = "Hoạt động"
                b.tvAccountStatus.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_completed_bg))
                b.tvAccountStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_completed_fg))
                b.btnToggleLock.text = "Khóa"
                b.btnToggleLock.setTextColor(ContextCompat.getColor(ctx, R.color.error))
                b.btnToggleLock.strokeColor = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.error))
            }

            val isSelf = user.uid == currentAdminUid
            b.btnToggleLock.isEnabled = !isSelf
            b.btnToggleLock.alpha = if (isSelf) 0.4f else 1f
            b.btnToggleLock.setOnClickListener { onToggleLock(user) }
        }
    }
}

class AdminBookingAdapter(
    private val onClick: (Booking) -> Unit
) : RecyclerView.Adapter<AdminBookingAdapter.VH>() {

    private var items: List<Booking> = emptyList()

    fun submitList(list: List<Booking>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAdminBookingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemAdminBookingBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(booking: Booking) {
            val ctx = b.root.context
            b.tvServiceName.text = booking.serviceName
            ImageLoader.load(
                imageView = b.ivServiceThumb,
                url = ImageDefaults.serviceUrl(booking.serviceName, booking.categoryName),
                fallbackRes = ImageDefaults.serviceDrawable(booking.serviceName, booking.categoryName),
                maxSizePx = 200
            )
            val providerText = booking.providerName?.takeIf { it.isNotBlank() } ?: "Chưa có thợ nhận"
            b.tvCustomerProvider.text = "KH: ${booking.customerName.ifBlank { "—" }} · Thợ: $providerText"
            b.tvSchedule.text = "Lịch hẹn: ${FormatUtils.formatTimestamp(booking.scheduledAt)}"
            b.tvTotal.text = FormatUtils.formatCurrency(booking.estimatedTotal)

            b.tvStatus.text = FormatUtils.bookingStatusLabel(booking.status, booking.completionRequested)
            val (bg, fg) = when (booking.status) {
                Constants.BOOKING_PENDING -> R.color.status_pending_bg to R.color.status_pending_fg
                Constants.BOOKING_ACCEPTED -> R.color.status_accepted_bg to R.color.status_accepted_fg
                Constants.BOOKING_IN_PROGRESS -> R.color.status_progress_bg to R.color.status_progress_fg
                Constants.BOOKING_COMPLETED -> R.color.status_completed_bg to R.color.status_completed_fg
                else -> R.color.status_cancelled_bg to R.color.status_cancelled_fg
            }
            b.tvStatus.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, bg))
            b.tvStatus.setTextColor(ContextCompat.getColor(ctx, fg))
            b.root.setOnClickListener { onClick(booking) }
        }
    }
}

class AdminCategoryAdapter(
    private val onToggle: (Category, Boolean) -> Unit,
    private val onEdit: (Category) -> Unit,
    private val onDelete: (Category) -> Unit
) : RecyclerView.Adapter<AdminCategoryAdapter.VH>() {

    private var items: List<Category> = emptyList()

    fun submitList(list: List<Category>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAdminCatalogBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemAdminCatalogBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: Category) {
            b.tvTitle.text = item.name
            b.tvSubtitle.text = item.description.ifBlank { "Không có mô tả" }
            b.tvMeta.text = "Thứ tự hiển thị: ${item.order}"
            val url = item.iconUrl.ifBlank { ImageDefaults.categoryUrl(item.name) }
            ImageLoader.load(
                imageView = b.ivThumb,
                url = url,
                fallbackRes = ImageDefaults.categoryDrawable(item.name),
                maxSizePx = 240
            )
            b.switchActive.setOnCheckedChangeListener(null)
            b.switchActive.isChecked = item.isActive
            b.switchActive.setOnCheckedChangeListener { _, checked -> onToggle(item, checked) }
            b.btnEdit.setOnClickListener { onEdit(item) }
            b.btnDelete.setOnClickListener { onDelete(item) }
        }
    }
}

class AdminServiceAdapter(
    private val onToggle: (ServiceItem, Boolean) -> Unit,
    private val onEdit: (ServiceItem) -> Unit,
    private val onDelete: (ServiceItem) -> Unit
) : RecyclerView.Adapter<AdminServiceAdapter.VH>() {

    private var items: List<ServiceItem> = emptyList()

    fun submitList(list: List<ServiceItem>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAdminCatalogBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemAdminCatalogBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: ServiceItem) {
            b.tvTitle.text = item.name + if (item.isFeatured) " ★" else ""
            b.tvSubtitle.text = item.categoryName.ifBlank { "Chưa phân loại" } +
                if (item.description.isNotBlank()) " · ${item.description}" else ""
            b.tvMeta.text = "Giá tham khảo: ${FormatUtils.formatCurrency(item.basePrice)}"
            val url = item.imageUrl.ifBlank { ImageDefaults.serviceUrl(item.name, item.categoryName) }
            ImageLoader.load(
                imageView = b.ivThumb,
                url = url,
                fallbackRes = ImageDefaults.serviceDrawable(item.name, item.categoryName),
                maxSizePx = 240
            )
            b.switchActive.setOnCheckedChangeListener(null)
            b.switchActive.isChecked = item.isActive
            b.switchActive.setOnCheckedChangeListener { _, checked -> onToggle(item, checked) }
            b.btnEdit.setOnClickListener { onEdit(item) }
            b.btnDelete.setOnClickListener { onDelete(item) }
        }
    }
}

class AdminPromotionAdapter(
    private val onToggle: (Promotion, Boolean) -> Unit,
    private val onEdit: (Promotion) -> Unit,
    private val onDelete: (Promotion) -> Unit
) : RecyclerView.Adapter<AdminPromotionAdapter.VH>() {

    private var items: List<Promotion> = emptyList()

    fun submitList(list: List<Promotion>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAdminPromotionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemAdminPromotionBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: Promotion) {
            b.tvCode.text = item.code
            b.tvDiscount.text = if (item.discountType == "PERCENT") {
                "Giảm ${item.discountValue.toInt()}%"
            } else {
                "Giảm ${FormatUtils.formatCurrency(item.discountValue)}"
            }
            b.tvTitle.text = item.title
            b.tvDescription.text = item.description.ifBlank { "Không có mô tả chi tiết." }
            b.switchActive.setOnCheckedChangeListener(null)
            b.switchActive.isChecked = item.isActive
            b.switchActive.setOnCheckedChangeListener { _, checked -> onToggle(item, checked) }
            b.btnEdit.setOnClickListener { onEdit(item) }
            b.btnDelete.setOnClickListener { onDelete(item) }
        }
    }
}

class AdminComplaintAdapter(
    private val onHandle: (Complaint) -> Unit
) : RecyclerView.Adapter<AdminComplaintAdapter.VH>() {

    private var items: List<Complaint> = emptyList()

    fun submitList(list: List<Complaint>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAdminSupportBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemAdminSupportBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: Complaint) {
            val ctx = b.root.context
            b.tvTitle.text = "Khiếu nại đơn: ${item.bookingId.take(8)}..."
            b.tvContent.text = item.content
            b.tvMeta.text = "KH: ${item.customerId.take(8)}... · ${FormatUtils.formatTimestamp(item.createdAt)}"

            if (item.resolution.isNotBlank()) {
                b.tvResolution.visibility = View.VISIBLE
                b.tvResolution.text = "Hướng giải quyết: ${item.resolution}"
            } else {
                b.tvResolution.visibility = View.GONE
            }

            val (label, bg, fg) = when (item.status) {
                "RESOLVED" -> Triple("Đã xử lý", R.color.status_completed_bg, R.color.status_completed_fg)
                "REJECTED" -> Triple("Từ chối", R.color.status_cancelled_bg, R.color.status_cancelled_fg)
                else -> Triple("Đang mở", R.color.status_pending_bg, R.color.status_pending_fg)
            }
            b.tvStatus.text = label
            b.tvStatus.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, bg))
            b.tvStatus.setTextColor(ContextCompat.getColor(ctx, fg))
            b.btnHandle.setOnClickListener { onHandle(item) }
        }
    }
}

class AdminReportAdapter(
    private val onHandle: (Report) -> Unit
) : RecyclerView.Adapter<AdminReportAdapter.VH>() {

    private var items: List<Report> = emptyList()

    fun submitList(list: List<Report>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAdminSupportBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemAdminSupportBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: Report) {
            val ctx = b.root.context
            b.tvTitle.text = "Báo cáo ${item.targetType}: ${item.targetId.take(8)}..."
            b.tvContent.text = item.reason
            b.tvMeta.text = "Người báo cáo (${item.reporterRole}) · ${FormatUtils.formatTimestamp(item.createdAt)}"

            if (item.adminNote.isNotBlank()) {
                b.tvResolution.visibility = View.VISIBLE
                b.tvResolution.text = "Ghi chú Admin: ${item.adminNote}"
            } else {
                b.tvResolution.visibility = View.GONE
            }

            val (label, bg, fg) = when (item.status) {
                "RESOLVED" -> Triple("Đã xử lý", R.color.status_completed_bg, R.color.status_completed_fg)
                "DISMISSED" -> Triple("Bỏ qua", R.color.status_cancelled_bg, R.color.status_cancelled_fg)
                else -> Triple("Đang mở", R.color.status_pending_bg, R.color.status_pending_fg)
            }
            b.tvStatus.text = label
            b.tvStatus.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, bg))
            b.tvStatus.setTextColor(ContextCompat.getColor(ctx, fg))
            b.btnHandle.setOnClickListener { onHandle(item) }
        }
    }
}

class AdminReviewAdapter(
    private val onDelete: (Review) -> Unit
) : RecyclerView.Adapter<AdminReviewAdapter.VH>() {

    private var items: List<Review> = emptyList()

    fun submitList(list: List<Review>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAdminReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemAdminReviewBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: Review) {
            b.tvReviewer.text = item.customerName.ifBlank { "Khách hàng" }
            b.tvRating.text = "★ ${item.rating}/5"
            b.tvService.text = item.serviceName
            b.tvComment.text = item.comment.ifBlank { "(Không có bình luận)" }
            b.tvTime.text = FormatUtils.formatTimestamp(item.createdAt)
            b.btnDelete.setOnClickListener { onDelete(item) }
        }
    }
}

class AdminLogAdapter : RecyclerView.Adapter<AdminLogAdapter.VH>() {

    private var items: List<AdminLog> = emptyList()

    fun submitList(list: List<AdminLog>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAdminLogBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemAdminLogBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: AdminLog) {
            b.tvAction.text = "${item.action} · ${item.targetType}"
            b.tvTime.text = FormatUtils.formatTimestamp(item.createdAt)
            b.tvDetail.text = item.detail
            b.tvAdminName.text = "Thực hiện bởi: ${item.adminName}"
        }
    }
}
