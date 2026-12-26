package com.example.homeservice.ui.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.R
import com.example.homeservice.data.model.Booking
import com.example.homeservice.data.model.BookingStatusHistory
import com.example.homeservice.databinding.DialogAdminBookingDetailBinding
import com.example.homeservice.databinding.DialogAdminBookingHistoryBinding
import com.example.homeservice.databinding.DialogAdminNoteActionBinding
import com.example.homeservice.databinding.FragmentAdminBookingsBinding
import com.example.homeservice.databinding.ItemHistoryBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.UiState
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.launch

class AdminBookingsFragment : Fragment() {

    private var _binding: FragmentAdminBookingsBinding? = null
    private val binding get() = _binding!!
    private val mainActivity get() = requireActivity() as AdminMainActivity

    private lateinit var adapter: AdminBookingAdapter
    private var allBookings: List<Booking> = emptyList()
    private var statusFilter: String? = null
    private var pendingHistoryBooking: Booking? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminBookingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = AdminBookingAdapter { booking -> showBookingDetailDialog(booking) }
        binding.rvBookings.layoutManager = LinearLayoutManager(requireContext())
        binding.rvBookings.adapter = adapter

        binding.etSearch.doAfterTextChanged { applySearch() }

        binding.chipGroupStatus.setOnCheckedStateChangeListener { _, checkedIds ->
            statusFilter = when (checkedIds.firstOrNull()) {
                R.id.chipPending -> Constants.BOOKING_PENDING
                R.id.chipAccepted -> Constants.BOOKING_ACCEPTED
                R.id.chipInProgress -> Constants.BOOKING_IN_PROGRESS
                R.id.chipCompleted -> Constants.BOOKING_COMPLETED
                R.id.chipCancelled -> Constants.BOOKING_CANCELLED
                else -> null
            }
            mainActivity.adminViewModel.loadBookings(statusFilter)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    mainActivity.adminViewModel.bookingsState.collect { state ->
                        when (state) {
                            is UiState.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                                binding.tvEmpty.visibility = View.GONE
                            }
                            is UiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                allBookings = state.data
                                applySearch()
                            }
                            is UiState.Empty -> {
                                binding.progressBar.visibility = View.GONE
                                allBookings = emptyList()
                                adapter.submitList(emptyList())
                                binding.tvEmpty.visibility = View.VISIBLE
                                binding.tvEmpty.text = "Không có đơn đặt dịch vụ nào."
                            }
                            is UiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.tvEmpty.visibility = View.VISIBLE
                                binding.tvEmpty.text = state.message
                            }
                            else -> Unit
                        }
                    }
                }
                launch {
                    mainActivity.adminViewModel.bookingHistoryState.collect { state ->
                        val target = pendingHistoryBooking ?: return@collect
                        when (state) {
                            is UiState.Success -> {
                                pendingHistoryBooking = null
                                showBookingHistoryDialog(target, state.data)
                            }
                            is UiState.Empty -> {
                                pendingHistoryBooking = null
                                showBookingHistoryDialog(target, emptyList())
                            }
                            is UiState.Error -> {
                                pendingHistoryBooking = null
                                Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        mainActivity.adminViewModel.loadBookings(statusFilter)
    }

    private fun applySearch() {
        val query = binding.etSearch.text?.toString()?.trim()?.lowercase().orEmpty()
        val filtered = if (query.isEmpty()) {
            allBookings
        } else {
            allBookings.filter { b ->
                listOf(b.serviceName, b.customerName, b.providerName.orEmpty(), b.id, b.addressSnapshot.fullAddress)
                    .joinToString(" ").lowercase().contains(query)
            }
        }
        adapter.submitList(filtered)
        binding.tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showBookingDetailDialog(booking: Booking) {
        val ctx = requireContext()
        val dialog = BottomSheetDialog(ctx)
        val db = DialogAdminBookingDetailBinding.inflate(layoutInflater)
        dialog.setContentView(db.root)

        db.tvServiceName.text = booking.serviceName.ifBlank { "Dịch vụ" }
        db.tvStatus.text = FormatUtils.bookingStatusLabel(booking.status, booking.completionRequested)
        val (bgRes, fgRes) = when (booking.status) {
            Constants.BOOKING_PENDING -> R.color.status_pending_bg to R.color.status_pending_fg
            Constants.BOOKING_ACCEPTED -> R.color.status_accepted_bg to R.color.status_accepted_fg
            Constants.BOOKING_IN_PROGRESS -> R.color.status_progress_bg to R.color.status_progress_fg
            Constants.BOOKING_COMPLETED -> R.color.status_completed_bg to R.color.status_completed_fg
            else -> R.color.status_cancelled_bg to R.color.status_cancelled_fg
        }
        db.tvStatus.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, bgRes))
        db.tvStatus.setTextColor(ContextCompat.getColor(ctx, fgRes))

        db.tvBookingId.text = "Mã: ${booking.id}"
        db.layoutBookingId.setOnClickListener {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("bookingId", booking.id))
            Toast.makeText(ctx, "Đã sao chép mã đơn", Toast.LENGTH_SHORT).show()
        }

        val phoneText = booking.customerPhone.ifBlank { "Chưa có SĐT" }
        db.tvCustomer.text = "${booking.customerName.ifBlank { "—" }} · $phoneText"
        db.tvProvider.text = booking.providerName?.takeIf { it.isNotBlank() } ?: "Chưa có thợ nhận"
        db.tvAddress.text = booking.addressSnapshot.fullAddress.ifBlank { "Chưa cập nhật địa chỉ" }
        db.tvSchedule.text = FormatUtils.formatTimestamp(booking.scheduledAt)

        val basePrice = if (booking.referencePrice > 0.0) booking.referencePrice else booking.estimatedTotal
        db.tvBasePrice.text = FormatUtils.formatCurrency(basePrice)
        if (booking.promoCode.isNotBlank() && booking.discountAmount > 0.0) {
            db.rowDiscount.visibility = View.VISIBLE
            db.tvPromoCodePill.text = booking.promoCode.trim().uppercase()
            db.tvDiscountAmount.text = "-${FormatUtils.formatCurrency(booking.discountAmount)}"
        } else {
            db.rowDiscount.visibility = View.GONE
        }
        val estimated = if (booking.estimatedTotal > 0.0) booking.estimatedTotal else (basePrice - booking.discountAmount).coerceAtLeast(0.0)
        db.tvEstimatedTotal.text = FormatUtils.formatCurrency(estimated)

        if (booking.note.isNotBlank()) {
            db.cardNote.visibility = View.VISIBLE
            db.tvNote.text = booking.note
        } else {
            db.cardNote.visibility = View.GONE
        }

        if (booking.cancelReason.isNotBlank()) {
            db.cardCancelReason.visibility = View.VISIBLE
            db.tvCancelReason.text = booking.cancelReason
        } else {
            db.cardCancelReason.visibility = View.GONE
        }

        val canCancel = booking.status != Constants.BOOKING_COMPLETED && booking.status != Constants.BOOKING_CANCELLED
        db.btnCancelBooking.visibility = if (canCancel) View.VISIBLE else View.GONE
        db.btnCancelBooking.setOnClickListener {
            dialog.dismiss()
            showAdminCancelDialog(booking)
        }

        db.btnHistory.setOnClickListener {
            dialog.dismiss()
            pendingHistoryBooking = booking
            mainActivity.adminViewModel.loadBookingHistory(booking.id)
        }

        db.btnClose.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun showBookingHistoryDialog(booking: Booking, history: List<BookingStatusHistory>) {
        val ctx = requireContext()
        val dialog = BottomSheetDialog(ctx)
        val hb = DialogAdminBookingHistoryBinding.inflate(layoutInflater)
        dialog.setContentView(hb.root)

        hb.tvHistorySubtitle.text = "${booking.serviceName} · Mã: ${booking.id}"
        if (history.isEmpty()) {
            hb.tvEmptyHistory.visibility = View.VISIBLE
            hb.rvHistory.visibility = View.GONE
        } else {
            hb.tvEmptyHistory.visibility = View.GONE
            hb.rvHistory.visibility = View.VISIBLE
            hb.rvHistory.layoutManager = LinearLayoutManager(ctx)
            hb.rvHistory.adapter = object : androidx.recyclerview.widget.RecyclerView.Adapter<HistoryVH>() {
                override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryVH {
                    return HistoryVH(ItemHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false))
                }
                override fun onBindViewHolder(holder: HistoryVH, position: Int) {
                    val h = history[position]
                    val from = if (h.fromStatus.isBlank()) "Khởi tạo" else FormatUtils.bookingStatusLabel(h.fromStatus)
                    val to = FormatUtils.bookingStatusLabel(h.toStatus)
                    val roleLabel = when (h.changedByRole.uppercase()) {
                        Constants.ROLE_CUSTOMER -> "Khách hàng"
                        Constants.ROLE_PROVIDER -> "Thợ"
                        Constants.ROLE_ADMIN -> "Admin"
                        else -> h.changedByRole.ifBlank { "Hệ thống" }
                    }
                    holder.b.tvHistoryStatus.text = "$from → $to ($roleLabel)"
                    holder.b.tvHistoryNote.text = h.note.ifBlank { "Cập nhật trạng thái đơn hàng." }
                    holder.b.tvHistoryTime.text = FormatUtils.formatTimestamp(h.createdAt)
                }
                override fun getItemCount(): Int = history.size
            }
        }
        hb.btnCloseHistory.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private class HistoryVH(val b: ItemHistoryBinding) : androidx.recyclerview.widget.RecyclerView.ViewHolder(b.root)

    private fun showAdminCancelDialog(booking: Booking) {
        val ctx = requireContext()
        val dialog = BottomSheetDialog(ctx)
        val nb = DialogAdminNoteActionBinding.inflate(layoutInflater)
        dialog.setContentView(nb.root)

        nb.tvActionTitle.text = "Admin hủy đơn"
        nb.tvActionMessage.visibility = View.VISIBLE
        nb.tvActionMessage.text = "Đơn \"${booking.serviceName}\" của ${booking.customerName.ifBlank { "khách hàng" }}. Hệ thống sẽ gửi thông báo cho khách hàng và thợ (nếu có)."
        nb.tilNote.hint = "Lý do hủy đơn"
        nb.btnCancel.text = "Quay lại"
        nb.btnConfirm.text = "Xác nhận hủy"
        nb.btnConfirm.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.error))

        nb.btnCancel.setOnClickListener { dialog.dismiss() }
        nb.btnConfirm.setOnClickListener {
            mainActivity.adminViewModel.adminCancelBooking(booking, nb.etNote.text?.toString().orEmpty(), statusFilter)
            dialog.dismiss()
        }
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
