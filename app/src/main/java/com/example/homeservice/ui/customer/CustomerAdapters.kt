package com.example.homeservice.ui.customer

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.homeservice.R
import com.example.homeservice.data.model.Address
import com.example.homeservice.data.model.Booking
import com.example.homeservice.data.model.BookingStatusHistory
import com.example.homeservice.data.model.Category
import com.example.homeservice.data.model.NotificationItem
import com.example.homeservice.data.model.Promotion
import com.example.homeservice.data.model.ProviderPublicInfo
import com.example.homeservice.data.model.Review
import com.example.homeservice.data.model.ServiceItem
import com.example.homeservice.databinding.ItemAddressBinding
import com.example.homeservice.databinding.ItemBookingBinding
import com.example.homeservice.databinding.ItemCategoryBinding
import com.example.homeservice.databinding.ItemHistoryBinding
import com.example.homeservice.databinding.ItemNotificationBinding
import com.example.homeservice.databinding.ItemPromotionBinding
import com.example.homeservice.databinding.ItemProviderBinding
import com.example.homeservice.databinding.ItemReviewBinding
import com.example.homeservice.databinding.ItemServiceBinding
import com.example.homeservice.databinding.ItemVoucherBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.ImageDefaults
import com.example.homeservice.utils.ImageLoader

fun applyBookingStatusStyle(textView: TextView, status: String, completionRequested: Boolean = false) {
    val ctx = textView.context
    textView.text = FormatUtils.bookingStatusLabel(status, completionRequested)
    val (bgRes, fgRes) = when (status) {
        Constants.BOOKING_PENDING -> R.color.status_pending_bg to R.color.status_pending_fg
        Constants.BOOKING_ACCEPTED -> R.color.status_accepted_bg to R.color.status_accepted_fg
        Constants.BOOKING_IN_PROGRESS -> R.color.status_progress_bg to R.color.status_progress_fg
        Constants.BOOKING_COMPLETED -> R.color.status_completed_bg to R.color.status_completed_fg
        Constants.BOOKING_CANCELLED, Constants.BOOKING_REJECTED -> R.color.status_cancelled_bg to R.color.status_cancelled_fg
        else -> R.color.surface_variant to R.color.on_surface_variant
    }
    textView.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, bgRes))
    textView.setTextColor(ContextCompat.getColor(ctx, fgRes))
}

fun formatPromoValue(item: Promotion): String {
    return if (item.discountType.equals("PERCENT", ignoreCase = true)) {
        "Giảm ${item.discountValue.toInt()}%"
    } else {
        "Giảm ${FormatUtils.formatCurrency(item.discountValue)}"
    }
}

class PromotionAdapter(
    private val onClick: (Promotion, Boolean) -> Unit = { _, _ -> },
    private val onSaveClick: (Promotion) -> Unit = {}
) : RecyclerView.Adapter<PromotionAdapter.VH>() {

    private val items = mutableListOf<Promotion>()
    private var savedCodes: Set<String> = emptySet()

    fun submitList(list: List<Promotion>, savedPromoCodes: Set<String> = savedCodes) {
        items.clear()
        items.addAll(list)
        savedCodes = savedPromoCodes.map { it.trim().uppercase() }.toSet()
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemPromotionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemPromotionBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: Promotion) {
            val ctx = binding.root.context
            val normalized = item.code.trim().uppercase()
            val isSaved = savedCodes.contains(normalized)

            binding.tvPromoCode.text = normalized.ifBlank { "ƯU ĐÃI" }
            binding.tvPromoTitle.text = item.title
            binding.tvPromoValue.text = formatPromoValue(item)

            if (isSaved) {
                binding.btnSavePromo.text = "Đã lưu"
                binding.btnSavePromo.isEnabled = false
                binding.btnSavePromo.backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.secondary_container))
                binding.btnSavePromo.setTextColor(ContextCompat.getColor(ctx, R.color.secondary_dark))
            } else {
                binding.btnSavePromo.text = "Lưu mã"
                binding.btnSavePromo.isEnabled = true
                binding.btnSavePromo.backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.white))
                binding.btnSavePromo.setTextColor(ContextCompat.getColor(ctx, R.color.provider_end))
            }

            binding.btnSavePromo.setOnClickListener {
                if (!isSaved) onSaveClick(item)
            }
            binding.root.setOnClickListener {
                onClick(item, isSaved)
            }
        }
    }
}

class VoucherAdapter(
    private val isUsedMode: Boolean = false,
    private val isUnsavedMode: Boolean = false,
    private val actionLabel: String = "Dùng ngay",
    private val selectedCode: String = "",
    private val onClick: (Promotion) -> Unit = {},
    private val onActionClick: (Promotion) -> Unit = {}
) : RecyclerView.Adapter<VoucherAdapter.VH>() {

    private val items = mutableListOf<Promotion>()
    private var currentSelectedCode: String = selectedCode.trim().uppercase()

    fun submitList(list: List<Promotion>, selectedPromoCode: String = currentSelectedCode) {
        items.clear()
        items.addAll(list)
        currentSelectedCode = selectedPromoCode.trim().uppercase()
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemVoucherBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemVoucherBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: Promotion) {
            val ctx = binding.root.context
            val code = item.code.trim().uppercase()
            val isSelected = !isUsedMode && currentSelectedCode.isNotEmpty() && currentSelectedCode == code

            binding.tvVoucherCode.text = code.ifBlank { "ƯU ĐÃI" }
            binding.tvVoucherTitle.text = item.title
            binding.tvVoucherSubtitle.text = item.description.ifBlank {
                if (isUsedMode) "Bạn đã sử dụng mã ưu đãi này." else "Áp dụng khi đặt dịch vụ trên HomeService."
            }
            binding.tvVoucherValue.text = if (item.discountValue > 0.0) {
                formatPromoValue(item)
            } else {
                "Đã dùng"
            }

            if (isUsedMode) {
                binding.cardVoucher.alpha = 0.72f
                binding.cardVoucher.strokeColor = ContextCompat.getColor(ctx, R.color.outline_subtle)
                binding.cardVoucher.strokeWidth = ctx.resources.displayMetrics.density.toInt().coerceAtLeast(1)
                binding.layoutVoucherBadge.setBackgroundColor(ContextCompat.getColor(ctx, R.color.surface_variant))
                binding.ivVoucherIcon.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.on_surface_muted))
                binding.tvVoucherValue.setTextColor(ContextCompat.getColor(ctx, R.color.on_surface_muted))
                binding.tvVoucherBadgeStatus.visibility = View.VISIBLE
                binding.tvVoucherBadgeStatus.text = "Đã sử dụng"
                binding.tvVoucherRule.text = "Đã dùng lượt của tài khoản này"
                binding.btnVoucherAction.visibility = View.GONE
            } else if (isUnsavedMode) {
                binding.cardVoucher.alpha = 0.96f
                binding.cardVoucher.strokeWidth = ctx.resources.displayMetrics.density.toInt().coerceAtLeast(1)
                binding.cardVoucher.strokeColor = ContextCompat.getColor(ctx, R.color.outline_strong)
                binding.layoutVoucherBadge.setBackgroundColor(ContextCompat.getColor(ctx, R.color.accent_bg))
                binding.ivVoucherIcon.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.accent))
                binding.tvVoucherValue.setTextColor(ContextCompat.getColor(ctx, R.color.accent_fg))
                binding.tvVoucherBadgeStatus.visibility = View.VISIBLE
                binding.tvVoucherBadgeStatus.text = "Chưa lưu"
                binding.tvVoucherBadgeStatus.backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_pending_bg))
                binding.tvVoucherBadgeStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_pending_fg))
                binding.tvVoucherRule.text = "Cần nhận mã trước khi dùng"
                binding.btnVoucherAction.visibility = View.VISIBLE
                binding.btnVoucherAction.text = actionLabel
            } else {
                binding.cardVoucher.alpha = 1f
                val strokePx = if (isSelected) {
                    (2 * ctx.resources.displayMetrics.density).toInt()
                } else {
                    ctx.resources.displayMetrics.density.toInt().coerceAtLeast(1)
                }
                binding.cardVoucher.strokeWidth = strokePx
                binding.cardVoucher.strokeColor = ContextCompat.getColor(
                    ctx,
                    if (isSelected) R.color.primary else R.color.outline_subtle
                )
                binding.layoutVoucherBadge.setBackgroundColor(ContextCompat.getColor(ctx, R.color.secondary_container))
                binding.ivVoucherIcon.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.secondary_dark))
                binding.tvVoucherValue.setTextColor(ContextCompat.getColor(ctx, R.color.secondary_dark))
                binding.tvVoucherBadgeStatus.visibility = if (isSelected) View.VISIBLE else View.GONE
                binding.tvVoucherBadgeStatus.text = "Đang chọn"
                binding.tvVoucherBadgeStatus.backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_accepted_bg))
                binding.tvVoucherBadgeStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_accepted_fg))
                binding.tvVoucherRule.text = "Còn 1 lượt • 1 lần/tài khoản"
                binding.btnVoucherAction.visibility = View.VISIBLE
                binding.btnVoucherAction.text = if (isSelected) "Đang chọn" else actionLabel
            }

            binding.btnVoucherAction.setOnClickListener {
                if (!isUsedMode) onActionClick(item)
            }
            binding.root.setOnClickListener {
                onClick(item)
            }
        }
    }
}

class CategoryAdapter(
    private val onClick: (Category) -> Unit
) : RecyclerView.Adapter<CategoryAdapter.VH>() {

    private val items = mutableListOf<Category>()

    fun submitList(list: List<Category>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemCategoryBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: Category) {
            binding.tvCategoryName.text = item.name
            val url = item.iconUrl.ifBlank { ImageDefaults.categoryUrl(item.name) }
            ImageLoader.load(
                imageView = binding.ivCategoryImage,
                url = url,
                fallbackRes = ImageDefaults.categoryDrawable(item.name),
                maxSizePx = 300
            )
            binding.root.setOnClickListener { onClick(item) }
        }
    }
}

class ServiceAdapter(
    private val onClick: (ServiceItem) -> Unit
) : RecyclerView.Adapter<ServiceAdapter.VH>() {

    private val items = mutableListOf<ServiceItem>()

    fun submitList(list: List<ServiceItem>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemServiceBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemServiceBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ServiceItem) {
            binding.tvServiceName.text = item.name
            binding.tvCategory.text = item.categoryName.ifBlank { "Dịch vụ tại nhà" }
            binding.tvDescription.text = item.description.ifBlank { "Chưa có mô tả chi tiết." }
            binding.tvPrice.text = FormatUtils.formatCurrency(item.basePrice)
            binding.tvFeaturedBadge.visibility = if (item.isFeatured) View.VISIBLE else View.GONE
            val url = item.imageUrl.ifBlank { ImageDefaults.serviceUrl(item.name, item.categoryName) }
            ImageLoader.load(
                imageView = binding.ivServiceImage,
                url = url,
                fallbackRes = ImageDefaults.serviceDrawable(item.name, item.categoryName),
                maxSizePx = 360
            )
            binding.root.setOnClickListener { onClick(item) }
        }
    }
}

class ProviderAdapter(
    private val onClick: (ProviderPublicInfo) -> Unit
) : RecyclerView.Adapter<ProviderAdapter.VH>() {

    private val items = mutableListOf<ProviderPublicInfo>()

    fun submitList(list: List<ProviderPublicInfo>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemProviderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemProviderBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ProviderPublicInfo) {
            val ctx = binding.root.context
            binding.tvProviderName.text = item.fullName
            binding.tvAvatarInitial.text = item.fullName.trim().firstOrNull()?.uppercase() ?: "T"
            ImageLoader.load(
                imageView = binding.ivAvatar,
                url = item.avatarUrl,
                fallbackRes = null,
                maxSizePx = 220,
                fallbackView = binding.tvAvatarInitial
            )
            if (item.isAvailable) {
                binding.tvAvailability.text = "Sẵn sàng"
                binding.tvAvailability.backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.status_completed_bg))
                binding.tvAvailability.setTextColor(ContextCompat.getColor(ctx, R.color.status_completed_fg))
            } else {
                binding.tvAvailability.text = "Tạm bận"
                binding.tvAvailability.backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.surface_variant))
                binding.tvAvailability.setTextColor(ContextCompat.getColor(ctx, R.color.on_surface_variant))
            }
            binding.tvRating.text = String.format("★ %.1f (%d đánh giá)", item.ratingAvg, item.ratingCount)
            binding.tvSkills.text = if (item.skills.isNotEmpty()) {
                item.skills.joinToString(" • ")
            } else {
                item.bio.ifBlank { "Thợ đã được kiểm duyệt" }
            }
            binding.root.setOnClickListener { onClick(item) }
        }
    }
}

class BookingAdapter(
    private val onClick: (Booking) -> Unit
) : RecyclerView.Adapter<BookingAdapter.VH>() {

    private val items = mutableListOf<Booking>()

    fun submitList(list: List<Booking>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemBookingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemBookingBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: Booking) {
            binding.tvServiceName.text = item.serviceName
            ImageLoader.load(
                imageView = binding.ivServiceThumb,
                url = ImageDefaults.serviceUrl(item.serviceName, item.categoryName),
                fallbackRes = ImageDefaults.serviceDrawable(item.serviceName, item.categoryName),
                maxSizePx = 220
            )
            applyBookingStatusStyle(binding.tvStatus, item.status, item.completionRequested)
            binding.tvSchedule.text = FormatUtils.formatTimestamp(item.scheduledAt)
            binding.tvAddress.text = item.addressSnapshot.fullAddress
            binding.tvPrice.text = FormatUtils.formatCurrency(item.referencePrice)
            binding.root.setOnClickListener { onClick(item) }
        }
    }
}

class AddressAdapter(
    private val selectMode: Boolean,
    private val onSelect: (Address) -> Unit,
    private val onEdit: (Address) -> Unit,
    private val onDelete: (Address) -> Unit
) : RecyclerView.Adapter<AddressAdapter.VH>() {

    private val items = mutableListOf<Address>()

    fun submitList(list: List<Address>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAddressBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemAddressBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: Address) {
            binding.tvLabel.text = item.label.ifBlank { "Địa chỉ" }
            binding.tvDefaultBadge.visibility = if (item.isDefault) View.VISIBLE else View.GONE
            binding.tvRecipient.text = "${item.recipientName} • ${item.phone}"
            binding.tvFullAddress.text = item.fullAddress
            binding.btnEdit.setOnClickListener { onEdit(item) }
            binding.btnDelete.setOnClickListener { onDelete(item) }
            binding.root.setOnClickListener {
                if (selectMode) onSelect(item) else onEdit(item)
            }
        }
    }
}

class ReviewAdapter : RecyclerView.Adapter<ReviewAdapter.VH>() {

    private val items = mutableListOf<Review>()

    fun submitList(list: List<Review>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemReviewBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: Review) {
            binding.tvReviewer.text = item.customerName.ifBlank { "Khách hàng" }
            binding.tvRating.text = "★ ${item.rating}/5"
            binding.tvComment.text = item.comment.ifBlank { "Không có nhận xét." }
            binding.tvDate.text = FormatUtils.formatTimestamp(item.createdAt)
        }
    }
}

class HistoryAdapter : RecyclerView.Adapter<HistoryAdapter.VH>() {

    private val items = mutableListOf<BookingStatusHistory>()

    fun submitList(list: List<BookingStatusHistory>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemHistoryBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: BookingStatusHistory) {
            val statusText = FormatUtils.bookingStatusLabel(item.toStatus)
            binding.tvHistoryStatus.text = if (item.fromStatus.isBlank()) {
                statusText
            } else {
                "${FormatUtils.bookingStatusLabel(item.fromStatus)} → $statusText"
            }
            binding.tvHistoryNote.text = item.note
            binding.tvHistoryTime.text = FormatUtils.formatTimestamp(item.createdAt)
        }
    }
}

class NotificationAdapter(
    private val onClick: (NotificationItem) -> Unit
) : RecyclerView.Adapter<NotificationAdapter.VH>() {

    private val items = mutableListOf<NotificationItem>()

    fun submitList(list: List<NotificationItem>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemNotificationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemNotificationBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: NotificationItem) {
            binding.tvTitle.text = item.title
            binding.tvBody.text = item.body
            binding.tvTime.text = FormatUtils.formatTimestamp(item.createdAt)
            val bgColor = if (item.isRead) R.color.surface else R.color.primary_container
            binding.cardNotification.setCardBackgroundColor(ContextCompat.getColor(binding.root.context, bgColor))
            binding.root.setOnClickListener { onClick(item) }
        }
    }
}
