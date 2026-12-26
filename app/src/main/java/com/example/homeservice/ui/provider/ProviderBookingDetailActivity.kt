package com.example.homeservice.ui.provider

import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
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
import com.example.homeservice.databinding.ActivityProviderBookingDetailBinding
import com.example.homeservice.ui.common.ChatActivity
import com.example.homeservice.ui.customer.HistoryAdapter
import com.example.homeservice.ui.customer.applyBookingStatusStyle
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.EdgeToEdgeUtils
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.BookingViewModel
import com.example.homeservice.viewmodel.ProviderViewModel
import kotlinx.coroutines.launch

class ProviderBookingDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProviderBookingDetailBinding
    private val bookingViewModel: BookingViewModel by viewModels()
    private val providerViewModel: ProviderViewModel by viewModels()
    private val chatRepository = ChatRepository()
    private lateinit var historyAdapter: HistoryAdapter
    private var currentBooking: Booking? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProviderBookingDetailBinding.inflate(layoutInflater)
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

        binding.btnCall.setOnClickListener { dialCustomer() }
        binding.btnChat.setOnClickListener { openChat() }
        binding.btnAccept.setOnClickListener { confirmAccept() }
        binding.btnReject.setOnClickListener { showRejectDialog() }
        binding.btnStart.setOnClickListener { confirmStart() }
        binding.btnRequestComplete.setOnClickListener { confirmRequestComplete() }

        observeData()
        bookingViewModel.observeBookingDetail(bookingId)
    }

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    bookingViewModel.bookingDetailState.collect { state ->
                        when (state) {
                            is UiState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is UiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                currentBooking = state.data
                                bindBooking(state.data)
                            }
                            is UiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                Toast.makeText(
                                    this@ProviderBookingDetailActivity,
                                    state.message,
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            else -> Unit
                        }
                    }
                }
                launch {
                    bookingViewModel.historyState.collect { state ->
                        if (state is UiState.Success) {
                            historyAdapter.submitList(state.data)
                        }
                    }
                }
                launch {
                    providerViewModel.actionMessage.collect { event ->
                        event?.let { (success, message) ->
                            Toast.makeText(
                                this@ProviderBookingDetailActivity,
                                message,
                                if (success) Toast.LENGTH_SHORT else Toast.LENGTH_LONG
                            ).show()
                            providerViewModel.clearActionMessage()
                            currentBooking?.id?.let { bookingViewModel.observeBookingDetail(it) }
                        }
                    }
                }
                launch {
                    providerViewModel.isBusy.collect { busy ->
                        binding.progressBar.visibility = if (busy) View.VISIBLE else View.GONE
                        binding.btnAccept.isEnabled = !busy
                        binding.btnReject.isEnabled = !busy
                        binding.btnStart.isEnabled = !busy
                        binding.btnRequestComplete.isEnabled = !busy
                    }
                }
            }
        }
    }

    private fun bindBooking(booking: Booking) {
        val uid = providerViewModel.currentUid()
        applyBookingStatusStyle(binding.tvStatus, booking.status, booking.completionRequested)
        updateStepper(booking.status)

        val customerName = booking.customerName.ifBlank { "Khách hàng" }
        binding.tvCustomerInitial.text = customerName.trim().firstOrNull()?.uppercase() ?: "K"
        binding.tvCustomerName.text = customerName
        val phone = booking.customerPhone.ifBlank { booking.addressSnapshot.phone }
        binding.tvCustomerPhone.text = phone.ifBlank { "Chưa có số điện thoại" }

        binding.tvServiceName.text = booking.serviceName
        binding.tvCategory.text = booking.categoryName.ifBlank { "Dịch vụ tại nhà" }

        val total = if (booking.estimatedTotal > 0.0) booking.estimatedTotal else booking.referencePrice
        binding.tvPrice.text = if (booking.discountAmount > 0.0) {
            "${FormatUtils.formatCurrency(total)} (Gốc ${FormatUtils.formatCurrency(booking.referencePrice)} · Mã ${booking.promoCode})"
        } else {
            FormatUtils.formatCurrency(total)
        }

        binding.tvSchedule.text = "Lịch hẹn: ${FormatUtils.formatTimestamp(booking.scheduledAt)}"
        binding.tvAddress.text = "Địa chỉ: ${booking.addressSnapshot.fullAddress.ifBlank { "Chưa cập nhật" }}"
        binding.tvNote.text = if (booking.note.isNotBlank()) "Ghi chú từ khách: ${booking.note}" else "Ghi chú: Không có"

        binding.tvWaitingConfirmBanner.visibility =
            if (booking.status == Constants.BOOKING_IN_PROGRESS && booking.completionRequested) {
                View.VISIBLE
            } else {
                View.GONE
            }

        if (booking.cancelReason.isNotBlank()) {
            binding.tvCancelReason.text = "Lý do hủy / từ chối: ${booking.cancelReason}"
            binding.tvCancelReason.visibility = View.VISIBLE
        } else {
            binding.tvCancelReason.visibility = View.GONE
        }

        val isMine = !uid.isNullOrBlank() && booking.providerId == uid
        val isDirectToMe = !uid.isNullOrBlank() && booking.preferredProviderId == uid
        val canChat = isMine && !booking.providerId.isNullOrBlank()
        val canCall = phone.isNotBlank() && (isMine || isDirectToMe)

        binding.btnCall.visibility = if (canCall) View.VISIBLE else View.GONE
        binding.btnChat.visibility = if (canChat) View.VISIBLE else View.GONE
        binding.layoutContactButtons.visibility = if (canCall || canChat) View.VISIBLE else View.GONE

        // Contextual footer actions
        binding.btnAccept.visibility = View.GONE
        binding.btnReject.visibility = View.GONE
        binding.btnStart.visibility = View.GONE
        binding.btnRequestComplete.visibility = View.GONE

        when {
            booking.status == Constants.BOOKING_PENDING && booking.providerId.isNullOrBlank() -> {
                binding.layoutBottomActions.visibility = View.VISIBLE
                binding.btnAccept.visibility = View.VISIBLE
                binding.btnReject.visibility = if (isDirectToMe) View.VISIBLE else View.GONE
            }
            isMine && booking.status == Constants.BOOKING_ACCEPTED -> {
                binding.layoutBottomActions.visibility = View.VISIBLE
                binding.btnStart.visibility = View.VISIBLE
            }
            isMine && booking.status == Constants.BOOKING_IN_PROGRESS && !booking.completionRequested -> {
                binding.layoutBottomActions.visibility = View.VISIBLE
                binding.btnRequestComplete.visibility = View.VISIBLE
            }
            else -> binding.layoutBottomActions.visibility = View.GONE
        }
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
            view.backgroundTintList = ColorStateList.valueOf(colors[index])
        }
    }

    private fun dialCustomer() {
        val booking = currentBooking ?: return
        val phone = booking.customerPhone.ifBlank { booking.addressSnapshot.phone }
        if (phone.isBlank()) {
            Toast.makeText(this, "Khách hàng chưa cung cấp số điện thoại.", Toast.LENGTH_SHORT).show()
            return
        }
        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
    }

    private fun openChat() {
        val booking = currentBooking ?: return
        lifecycleScope.launch {
            chatRepository.getOrCreateConversationForBooking(booking)
                .onSuccess { conv ->
                    startActivity(Intent(this@ProviderBookingDetailActivity, ChatActivity::class.java).apply {
                        putExtra(Constants.EXTRA_CONVERSATION_ID, conv.id)
                        putExtra(Constants.EXTRA_CHAT_TITLE, booking.customerName.ifBlank { "Khách hàng" })
                    })
                }
                .onFailure {
                    Toast.makeText(this@ProviderBookingDetailActivity, it.message, Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun confirmAccept() {
        val booking = currentBooking ?: return
        AlertDialog.Builder(this)
            .setTitle("Nhận công việc")
            .setMessage("Xác nhận nhận đơn \"${booking.serviceName}\"?")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Nhận việc") { _, _ ->
                providerViewModel.acceptBooking(booking.id)
            }
            .show()
    }

    private fun showRejectDialog() {
        val booking = currentBooking ?: return
        val input = EditText(this).apply {
            hint = "Nhập lý do từ chối (tùy chọn)"
            setPadding(48, 32, 48, 24)
        }
        AlertDialog.Builder(this)
            .setTitle("Từ chối yêu cầu")
            .setView(input)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Từ chối") { _, _ ->
                providerViewModel.rejectBooking(booking.id, input.text.toString())
            }
            .show()
    }

    private fun confirmStart() {
        val booking = currentBooking ?: return
        AlertDialog.Builder(this)
            .setTitle("Bắt đầu công việc")
            .setMessage("Xác nhận bắt đầu thực hiện \"${booking.serviceName}\"?")
            .setNegativeButton("Chưa", null)
            .setPositiveButton("Bắt đầu") { _, _ ->
                providerViewModel.startBooking(booking.id)
            }
            .show()
    }

    private fun confirmRequestComplete() {
        val booking = currentBooking ?: return
        AlertDialog.Builder(this)
            .setTitle("Báo hoàn thành")
            .setMessage("Gửi yêu cầu để khách hàng xác nhận hoàn thành \"${booking.serviceName}\"?")
            .setNegativeButton("Chưa", null)
            .setPositiveButton("Gửi xác nhận") { _, _ ->
                providerViewModel.requestCompletion(booking.id)
            }
            .show()
    }
}
