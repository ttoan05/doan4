package com.example.homeservice.ui.provider

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.homeservice.R
import com.example.homeservice.data.model.Booking
import com.example.homeservice.databinding.ItemProviderJobBinding
import com.example.homeservice.ui.customer.applyBookingStatusStyle
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.ImageDefaults
import com.example.homeservice.utils.ImageLoader

class ProviderAvailableJobAdapter(
    private val currentUid: String?,
    private val onItemClick: (Booking) -> Unit,
    private val onAccept: (Booking) -> Unit,
    private val onReject: (Booking) -> Unit
) : RecyclerView.Adapter<ProviderAvailableJobAdapter.VH>() {

    private val items = mutableListOf<Booking>()

    fun submitList(list: List<Booking>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemProviderJobBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemProviderJobBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: Booking) {
            val ctx = binding.root.context
            val isDirect = !currentUid.isNullOrBlank() && item.preferredProviderId == currentUid

            binding.tvServiceName.text = item.serviceName
            binding.tvCustomerName.text = "Khách: ${item.customerName.ifBlank { "Khách hàng" }}"
            ImageLoader.load(
                imageView = binding.ivServiceThumb,
                url = ImageDefaults.serviceUrl(item.serviceName, item.categoryName),
                fallbackRes = ImageDefaults.serviceDrawable(item.serviceName, item.categoryName),
                maxSizePx = 220
            )
            binding.tvSchedule.text = FormatUtils.formatTimestamp(item.scheduledAt)
            binding.tvAddress.text = item.addressSnapshot.fullAddress.ifBlank { "Chưa cập nhật địa chỉ" }

            val total = if (item.estimatedTotal > 0.0) item.estimatedTotal else item.referencePrice
            binding.tvPrice.text = FormatUtils.formatCurrency(total)

            if (isDirect) {
                binding.tvBadge.text = "Đặt trực tiếp"
                binding.tvBadge.backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.accent_bg))
                binding.tvBadge.setTextColor(ContextCompat.getColor(ctx, R.color.accent_fg))
            } else {
                binding.tvBadge.text = "Việc mới"
                binding.tvBadge.backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.secondary_container))
                binding.tvBadge.setTextColor(ContextCompat.getColor(ctx, R.color.secondary_dark))
            }

            if (item.note.isNotBlank()) {
                binding.tvNote.text = "Ghi chú: ${item.note}"
                binding.tvNote.visibility = View.VISIBLE
            } else {
                binding.tvNote.visibility = View.GONE
            }

            binding.layoutActions.visibility = View.VISIBLE
            binding.btnPrimaryAction.text = "Nhận việc"
            binding.btnPrimaryAction.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.secondary_dark))
            binding.btnPrimaryAction.setTextColor(ContextCompat.getColor(ctx, R.color.white))
            binding.btnPrimaryAction.setOnClickListener { onAccept(item) }

            if (isDirect) {
                binding.btnSecondaryAction.visibility = View.VISIBLE
                binding.btnSecondaryAction.text = "Từ chối"
                binding.btnSecondaryAction.setOnClickListener { onReject(item) }
            } else {
                binding.btnSecondaryAction.visibility = View.GONE
            }

            binding.root.setOnClickListener { onItemClick(item) }
        }
    }
}

class ProviderMyBookingAdapter(
    private val onItemClick: (Booking) -> Unit,
    private val onStart: (Booking) -> Unit,
    private val onRequestComplete: (Booking) -> Unit
) : RecyclerView.Adapter<ProviderMyBookingAdapter.VH>() {

    private val items = mutableListOf<Booking>()

    fun submitList(list: List<Booking>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemProviderJobBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemProviderJobBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: Booking) {
            val ctx = binding.root.context

            binding.tvServiceName.text = item.serviceName
            binding.tvCustomerName.text = "Khách: ${item.customerName.ifBlank { "Khách hàng" }}"
            ImageLoader.load(
                imageView = binding.ivServiceThumb,
                url = ImageDefaults.serviceUrl(item.serviceName, item.categoryName),
                fallbackRes = ImageDefaults.serviceDrawable(item.serviceName, item.categoryName),
                maxSizePx = 220
            )
            binding.tvSchedule.text = FormatUtils.formatTimestamp(item.scheduledAt)
            binding.tvAddress.text = item.addressSnapshot.fullAddress.ifBlank { "Chưa cập nhật địa chỉ" }

            val total = if (item.estimatedTotal > 0.0) item.estimatedTotal else item.referencePrice
            binding.tvPrice.text = FormatUtils.formatCurrency(total)

            applyBookingStatusStyle(binding.tvBadge, item.status, item.completionRequested)

            if (item.note.isNotBlank()) {
                binding.tvNote.text = "Ghi chú: ${item.note}"
                binding.tvNote.visibility = View.VISIBLE
            } else {
                binding.tvNote.visibility = View.GONE
            }

            binding.btnSecondaryAction.visibility = View.GONE
            when {
                item.status == Constants.BOOKING_ACCEPTED -> {
                    binding.layoutActions.visibility = View.VISIBLE
                    binding.btnPrimaryAction.text = "Bắt đầu làm"
                    binding.btnPrimaryAction.backgroundTintList =
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.primary))
                    binding.btnPrimaryAction.setOnClickListener { onStart(item) }
                }
                item.status == Constants.BOOKING_IN_PROGRESS && !item.completionRequested -> {
                    binding.layoutActions.visibility = View.VISIBLE
                    binding.btnPrimaryAction.text = "Báo hoàn thành"
                    binding.btnPrimaryAction.backgroundTintList =
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.secondary_dark))
                    binding.btnPrimaryAction.setTextColor(ContextCompat.getColor(ctx, R.color.white))
                    binding.btnPrimaryAction.setOnClickListener { onRequestComplete(item) }
                }
                else -> {
                    binding.layoutActions.visibility = View.GONE
                }
            }

            binding.root.setOnClickListener { onItemClick(item) }
        }
    }
}
