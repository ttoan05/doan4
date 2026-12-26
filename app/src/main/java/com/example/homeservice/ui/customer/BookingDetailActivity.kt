package com.example.homeservice.ui.customer

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.R
import com.example.homeservice.data.model.Booking
import com.example.homeservice.data.repository.ChatRepository
import com.example.homeservice.data.repository.CustomerRepository
import com.example.homeservice.databinding.ActivityBookingDetailBinding
import com.example.homeservice.databinding.DialogReviewBinding
import com.example.homeservice.ui.common.ChatActivity
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.EdgeToEdgeUtils
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.BookingViewModel
import kotlinx.coroutines.launch

class BookingDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBookingDetailBinding
    private val viewModel: BookingViewModel by viewModels()
    private val chatRepository = ChatRepository()
    private val customerRepository = CustomerRepository()
    private lateinit var historyAdapter: HistoryAdapter
    private var currentBooking: Booking? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBookingDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        binding.toolbar.setNavigationOnClickListener { finish() }

        val bookingId = intent.getStringExtra(Constants.EXTRA_BOOKING_ID).orEmpty()
        if (bookingId.isBlank()) {
            finish()
            return
        }

        historyAdapter = HistoryAdapter()
        binding.rvHistory.layoutManager = LinearLayoutManager(this)
        binding.rvHistory.adapter = historyAdapter

        binding.btnChat.setOnClickListener { openChat() }
        binding.btnCancel.setOnClickListener { showCancelDialog() }
        binding.btnConfirmComplete.setOnClickListener { showConfirmCompleteDialog() }
        binding.btnReview.setOnClickListener { showReviewDialog() }
        binding.btnComplaint.setOnClickListener { showComplaintDialog() }

        observeData()
        viewModel.observeBookingDetail(bookingId)
    }

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.bookingDetailState.collect { state ->
                        when (state) {
                            is UiState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is UiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                currentBooking = state.data
                                bindBooking(state.data)
                            }
                            is UiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                Toast.makeText(this@BookingDetailActivity, state.message, Toast.LENGTH_LONG).show()
                            }
                            else -> Unit
                        }
                    }
                }
                launch {
                    viewModel.historyState.collect { state ->
                        if (state is UiState.Success) {
                            historyAdapter.submitList(state.data)
                        }
                    }
                }
                launch {
                    viewModel.actionState.collect { state ->
                        when (state) {
                            is UiState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is UiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                Toast.makeText(this@BookingDetailActivity, state.data, Toast.LENGTH_SHORT).show()
                                viewModel.resetActionState()
                            }
                            is UiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                Toast.makeText(this@BookingDetailActivity, state.message, Toast.LENGTH_LONG).show()
                                viewModel.resetActionState()
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    private fun bindBooking(booking: Booking) {
        applyBookingStatusStyle(binding.tvStatus, booking.status, booking.completionRequested)
        updateStepper(booking.status)
        binding.tvServiceName.text = booking.serviceName
        binding.tvPrice.text = if (booking.discountAmount > 0.0) {
            val est = if (booking.estimatedTotal > 0.0) booking.estimatedTotal else (booking.referencePrice - booking.discountAmount).coerceAtLeast(0.0)
            "Tạm tính: ${FormatUtils.formatCurrency(est)} (Gốc ${FormatUtils.formatCurrency(booking.referencePrice)} • Giảm ${booking.promoCode}: -${FormatUtils.formatCurrency(booking.discountAmount)})"
        } else {
            "Giá tham khảo: ${FormatUtils.formatCurrency(booking.referencePrice)}"
        }
        binding.tvSchedule.text = "Lịch hẹn: ${FormatUtils.formatTimestamp(booking.scheduledAt)}"
        binding.tvAddress.text = "Địa chỉ: ${booking.addressSnapshot.recipientName} (${booking.addressSnapshot.phone})\n${booking.addressSnapshot.fullAddress}"
        binding.tvProvider.text = if (!booking.providerId.isNullOrBlank()) {
            "Thợ thực hiện: ${booking.providerName ?: "Đã phân công"}"
        } else {
            "Thợ thực hiện: Chưa có thợ nhận đơn"
        }
        binding.tvNote.text = if (booking.note.isNotBlank()) "Ghi chú: ${booking.note}" else "Ghi chú: Không có"

        if (booking.cancelReason.isNotBlank()) {
            binding.tvCancelReason.text = "Lý do hủy: ${booking.cancelReason}"
            binding.tvCancelReason.visibility = View.VISIBLE
        } else {
            binding.tvCancelReason.visibility = View.GONE
        }

        val canChat = !booking.providerId.isNullOrBlank()
        binding.btnChat.visibility = if (canChat) View.VISIBLE else View.GONE

        val canCancel = booking.status == Constants.BOOKING_PENDING || booking.status == Constants.BOOKING_ACCEPTED
        binding.btnCancel.visibility = if (canCancel) View.VISIBLE else View.GONE

        val canConfirm = booking.status == Constants.BOOKING_IN_PROGRESS && booking.completionRequested
        binding.btnConfirmComplete.visibility = if (canConfirm) View.VISIBLE else View.GONE

        val canReview = booking.status == Constants.BOOKING_COMPLETED && !booking.hasReview && !booking.providerId.isNullOrBlank()
        binding.btnReview.visibility = if (canReview) View.VISIBLE else View.GONE
    }

    private fun openChat() {
        val booking = currentBooking ?: return
        lifecycleScope.launch {
            chatRepository.getOrCreateConversationForBooking(booking)
                .onSuccess { conv ->
                    startActivity(Intent(this@BookingDetailActivity, ChatActivity::class.java).apply {
                        putExtra(Constants.EXTRA_CONVERSATION_ID, conv.id)
                        putExtra(Constants.EXTRA_CHAT_TITLE, booking.providerName ?: "Trao đổi đơn hàng")
                    })
                }
                .onFailure {
                    Toast.makeText(this@BookingDetailActivity, it.message, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun showCancelDialog() {
        val booking = currentBooking ?: return
        val input = EditText(this).apply { hint = "Lý do hủy (tùy chọn)" }
        AlertDialog.Builder(this)
            .setTitle("Hủy yêu cầu đặt dịch vụ")
            .setMessage("Bạn có chắc muốn hủy đơn \"${booking.serviceName}\"?")
            .setView(input)
            .setNegativeButton("Không", null)
            .setPositiveButton("Xác nhận hủy") { _, _ ->
                viewModel.cancelBooking(booking.id, input.text?.toString().orEmpty())
            }
            .show()
    }

    private fun showConfirmCompleteDialog() {
        val booking = currentBooking ?: return
        AlertDialog.Builder(this)
            .setTitle("Xác nhận hoàn thành")
            .setMessage("Bạn xác nhận thợ đã hoàn thành công việc \"${booking.serviceName}\"?")
            .setNegativeButton("Chưa", null)
            .setPositiveButton("Xác nhận") { _, _ ->
                viewModel.confirmCompleted(booking.id)
            }
            .show()
    }

    private fun updateStepper(status: String) {
        val activeColor = ContextCompat.getColor(this, R.color.primary)
        val completedColor = ContextCompat.getColor(this, R.color.secondary)
        val cancelColor = ContextCompat.getColor(this, R.color.error)
        val inactiveColor = ContextCompat.getColor(this, R.color.outline_subtle)

        val steps = listOf(binding.step1, binding.step2, binding.step3, binding.step4)
        val colors = when (status) {
            Constants.BOOKING_PENDING -> listOf(activeColor, inactiveColor, inactiveColor, inactiveColor)
            Constants.BOOKING_ACCEPTED -> listOf(activeColor, activeColor, inactiveColor, inactiveColor)
            Constants.BOOKING_IN_PROGRESS -> listOf(activeColor, activeColor, activeColor, inactiveColor)
            Constants.BOOKING_COMPLETED -> listOf(completedColor, completedColor, completedColor, completedColor)
            Constants.BOOKING_CANCELLED, Constants.BOOKING_REJECTED ->
                listOf(cancelColor, inactiveColor, inactiveColor, inactiveColor)
            else -> listOf(inactiveColor, inactiveColor, inactiveColor, inactiveColor)
        }
        steps.forEachIndexed { index, view ->
            view.backgroundTintList = android.content.res.ColorStateList.valueOf(colors[index])
        }
    }

    private fun showComplaintDialog() {
        val booking = currentBooking ?: return
        val input = EditText(this).apply {
            hint = "Mô tả vấn đề cần hỗ trợ / khiếu nại..."
            minLines = 3
        }
        AlertDialog.Builder(this)
            .setTitle("Báo cáo / Khiếu nại đơn hàng")
            .setView(input)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Gửi") { _, _ ->
                val text = input.text?.toString().orEmpty()
                lifecycleScope.launch {
                    customerRepository.submitComplaint(booking.id, booking.providerId, text)
                        .onSuccess {
                            Toast.makeText(
                                this@BookingDetailActivity,
                                "Đã gửi khiếu nại đến quản trị viên.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        .onFailure {
                            Toast.makeText(this@BookingDetailActivity, it.message, Toast.LENGTH_LONG).show()
                        }
                }
            }
            .show()
    }

    private fun showReviewDialog() {
        val booking = currentBooking ?: return
        val dialogBinding = DialogReviewBinding.inflate(LayoutInflater.from(this))
        AlertDialog.Builder(this)
            .setTitle("Đánh giá thợ")
            .setView(dialogBinding.root)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Gửi đánh giá") { _, _ ->
                val rating = dialogBinding.ratingBar.rating.toInt().coerceIn(1, 5)
                val comment = dialogBinding.etComment.text?.toString().orEmpty()
                viewModel.submitReview(booking, rating, comment)
            }
            .show()
    }
}
