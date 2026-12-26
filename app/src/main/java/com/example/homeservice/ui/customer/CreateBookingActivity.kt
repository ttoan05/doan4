package com.example.homeservice.ui.customer

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.R
import com.example.homeservice.data.model.AddressSnapshot
import com.example.homeservice.data.model.Promotion
import com.example.homeservice.data.model.VoucherOverview
import com.example.homeservice.data.repository.CustomerRepository
import com.example.homeservice.databinding.ActivityCreateBookingBinding
import com.example.homeservice.databinding.DialogSelectVoucherBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.BookingViewModel
import com.example.homeservice.viewmodel.CustomerViewModel
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.util.Calendar

class CreateBookingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreateBookingBinding
    private val bookingViewModel: BookingViewModel by viewModels()
    private val customerViewModel: CustomerViewModel by viewModels()
    private val customerRepository = CustomerRepository()

    private var selectedAddress: AddressSnapshot? = null
    private var scheduledCalendar: Calendar? = null
    private var appliedPromoCode: String = ""
    private var appliedPromoTitle: String = ""
    private var discountAmount: Double = 0.0
    private var currentBasePrice: Double = 0.0
    private var latestVoucherOverview: VoucherOverview = VoucherOverview()
    private var isVoucherOverviewLoaded: Boolean = false

    private val pickAddressLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val d = result.data!!
            selectedAddress = AddressSnapshot(
                label = d.getStringExtra("label").orEmpty(),
                recipientName = d.getStringExtra("recipientName").orEmpty(),
                phone = d.getStringExtra("phone").orEmpty(),
                fullAddress = d.getStringExtra("fullAddress").orEmpty()
            )
            renderAddress()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateBookingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar, includeIme = true)

        binding.toolbar.setNavigationOnClickListener { finish() }

        val serviceId = intent.getStringExtra(Constants.EXTRA_SERVICE_ID).orEmpty()
        val serviceName = intent.getStringExtra(Constants.EXTRA_SERVICE_NAME).orEmpty()
        val categoryId = intent.getStringExtra(Constants.EXTRA_CATEGORY_ID).orEmpty()
        val categoryName = intent.getStringExtra(Constants.EXTRA_CATEGORY_NAME).orEmpty()
        val basePrice = intent.getDoubleExtra(Constants.EXTRA_BASE_PRICE, 0.0)
        currentBasePrice = basePrice
        val preferredProviderId = intent.getStringExtra(Constants.EXTRA_PROVIDER_ID)
        val preferredProviderName = intent.getStringExtra(Constants.EXTRA_PROVIDER_NAME)

        binding.tvServiceName.text = serviceName
        binding.tvPrice.text = "Giá tham khảo: ${FormatUtils.formatCurrency(basePrice)}"
        if (!preferredProviderName.isNullOrBlank()) {
            binding.tvPreferredProvider.text = "Thợ ưu tiên: $preferredProviderName"
            binding.tvPreferredProvider.visibility = View.VISIBLE
        }

        binding.cardAddress.setOnClickListener {
            pickAddressLauncher.launch(Intent(this, AddressesActivity::class.java).apply {
                putExtra(Constants.EXTRA_SELECT_ADDRESS_MODE, true)
            })
        }

        binding.btnPickDateTime.setOnClickListener { showDateTimePicker() }

        renderCostSummary()
        renderVoucherCard()

        binding.cardPickVoucher.setOnClickListener {
            showVoucherPickerDialog()
        }

        binding.btnRemovePromo.setOnClickListener {
            clearAppliedPromo()
        }

        binding.btnApplyPromo.setOnClickListener {
            val code = binding.etPromoCode.text?.toString().orEmpty()
            lifecycleScope.launch {
                customerRepository.findPromotionByCode(code)
                    .onSuccess { promo ->
                        applyPromotion(promo)
                    }
                    .onFailure { err ->
                        appliedPromoCode = ""
                        appliedPromoTitle = ""
                        discountAmount = 0.0
                        binding.tvPromoStatus.setTextColor(ContextCompat.getColor(this@CreateBookingActivity, R.color.error))
                        binding.tvPromoStatus.text = err.message
                        binding.tvPromoStatus.visibility = View.VISIBLE
                        renderCostSummary()
                        renderVoucherCard()
                        if (err is CustomerRepository.PromoNotSavedException) {
                            showClaimRequiredDialog(err.promo) {
                                customerViewModel.loadVoucherOverview()
                            }
                        }
                    }
            }
        }

        binding.btnSubmitBooking.setOnClickListener {
            val address = selectedAddress
            val cal = scheduledCalendar
            if (address == null || address.fullAddress.isBlank()) {
                Toast.makeText(this, "Vui lòng chọn địa chỉ thực hiện.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (cal == null) {
                Toast.makeText(this, "Vui lòng chọn ngày và giờ mong muốn.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (cal.timeInMillis < System.currentTimeMillis() - 60_000) {
                Toast.makeText(this, "Thời gian hẹn phải ở tương lai.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            bookingViewModel.createBooking(
                serviceId = serviceId,
                serviceName = serviceName,
                categoryId = categoryId,
                categoryName = categoryName,
                referencePrice = basePrice,
                addressSnapshot = address,
                scheduledAt = Timestamp(cal.time),
                note = binding.etNote.text?.toString().orEmpty(),
                preferredProviderId = preferredProviderId,
                promoCode = appliedPromoCode,
                discountAmount = discountAmount
            )
        }

        observeData()
        customerViewModel.loadAddresses()
        customerViewModel.loadVoucherOverview()
    }

    private fun renderCostSummary() {
        binding.tvCostBase.text = "Giá dịch vụ tham khảo: ${FormatUtils.formatCurrency(currentBasePrice)}"
        if (discountAmount > 0.0) {
            binding.tvCostDiscount.text = "Giảm giá ($appliedPromoCode): -${FormatUtils.formatCurrency(discountAmount)}"
            binding.tvCostDiscount.visibility = View.VISIBLE
        } else {
            binding.tvCostDiscount.visibility = View.GONE
        }
        val total = (currentBasePrice - discountAmount).coerceAtLeast(0.0)
        binding.tvCostTotal.text = "Tổng tạm tính: ${FormatUtils.formatCurrency(total)}"
    }

    private fun renderVoucherCard() {
        if (appliedPromoCode.isNotBlank() && discountAmount > 0.0) {
            binding.tvPickedVoucherTitle.text = "Đã chọn: $appliedPromoCode (-${FormatUtils.formatCurrency(discountAmount)})"
            binding.tvPickedVoucherTitle.setTextColor(ContextCompat.getColor(this, R.color.secondary_dark))
            binding.tvPickedVoucherSub.text = appliedPromoTitle.ifBlank { "Nhấn để đổi mã ưu đãi khác" }
            binding.btnRemovePromo.visibility = View.VISIBLE
        } else if (!isVoucherOverviewLoaded) {
            binding.tvPickedVoucherTitle.text = "Chọn voucher ưu đãi"
            binding.tvPickedVoucherTitle.setTextColor(ContextCompat.getColor(this, R.color.on_surface))
            binding.tvPickedVoucherSub.text = "Đang tải danh sách ưu đãi..."
            binding.btnRemovePromo.visibility = View.GONE
        } else {
            val savedCount = latestVoucherOverview.savedVouchers.size
            val totalAvail = latestVoucherOverview.availablePromotions.size
            binding.tvPickedVoucherTitle.text = when {
                savedCount > 0 -> "Chọn voucher đã lưu ($savedCount)"
                totalAvail > 0 -> "Chọn ưu đãi ($totalAvail chưa lưu)"
                else -> "Chọn voucher ưu đãi"
            }
            binding.tvPickedVoucherTitle.setTextColor(ContextCompat.getColor(this, R.color.on_surface))
            binding.tvPickedVoucherSub.text = when {
                savedCount > 0 -> "Nhấn để chọn nhanh, không cần nhập tay"
                totalAvail > 0 -> "Bạn cần nhận/lưu mã trước khi áp dụng"
                else -> "Hiện không có mã khả dụng cho tài khoản này"
            }
            binding.btnRemovePromo.visibility = View.GONE
        }
    }

    private fun applyPromotion(promo: Promotion) {
        val code = promo.code.trim().uppercase()
        appliedPromoCode = code
        appliedPromoTitle = promo.title
        discountAmount = if (promo.discountType.equals("PERCENT", ignoreCase = true)) {
            (currentBasePrice * promo.discountValue / 100.0).coerceIn(0.0, currentBasePrice)
        } else {
            promo.discountValue.coerceIn(0.0, currentBasePrice)
        }
        binding.etPromoCode.setText(code)
        binding.tvPromoStatus.setTextColor(ContextCompat.getColor(this, R.color.secondary_dark))
        binding.tvPromoStatus.text = "Đã áp dụng mã $code: ${promo.title}"
        binding.tvPromoStatus.visibility = View.VISIBLE
        renderCostSummary()
        renderVoucherCard()
    }

    private fun clearAppliedPromo() {
        appliedPromoCode = ""
        appliedPromoTitle = ""
        discountAmount = 0.0
        binding.etPromoCode.setText("")
        binding.tvPromoStatus.visibility = View.GONE
        renderCostSummary()
        renderVoucherCard()
    }

    private fun showVoucherPickerDialog() {
        val dialog = BottomSheetDialog(this)
        val db = DialogSelectVoucherBinding.inflate(layoutInflater)
        dialog.setContentView(db.root)

        val savedAdapter = VoucherAdapter(
            isUsedMode = false,
            isUnsavedMode = false,
            actionLabel = "Chọn",
            selectedCode = appliedPromoCode,
            onClick = { promo ->
                applyPromotion(promo)
                dialog.dismiss()
            },
            onActionClick = { promo ->
                applyPromotion(promo)
                dialog.dismiss()
            }
        )
        var refreshPickerCallback: (() -> Unit)? = null
        val otherAdapter = VoucherAdapter(
            isUsedMode = false,
            isUnsavedMode = true,
            actionLabel = "Lưu mã",
            selectedCode = "",
            onClick = { promo ->
                showClaimRequiredDialog(promo) {
                    refreshPickerCallback?.invoke()
                }
            },
            onActionClick = { promo ->
                showClaimRequiredDialog(promo) {
                    refreshPickerCallback?.invoke()
                }
            }
        )

        db.rvSavedVouchers.layoutManager = LinearLayoutManager(this)
        db.rvSavedVouchers.adapter = savedAdapter
        db.rvOtherPromos.layoutManager = LinearLayoutManager(this)
        db.rvOtherPromos.adapter = otherAdapter

        db.btnClearSelectedPromo.visibility = if (appliedPromoCode.isNotBlank()) View.VISIBLE else View.GONE
        db.btnClearSelectedPromo.setOnClickListener {
            clearAppliedPromo()
            dialog.dismiss()
        }
        db.btnClosePicker.setOnClickListener { dialog.dismiss() }

        fun renderPicker(overview: VoucherOverview) {
            val savedList = overview.savedVouchers
            val otherList = overview.availablePromotions.filter { promo ->
                !overview.savedPromoCodes.contains(promo.code.trim().uppercase())
            }

            if (savedList.isNotEmpty()) {
                db.tvSavedHeader.visibility = View.VISIBLE
                db.rvSavedVouchers.visibility = View.VISIBLE
                savedAdapter.submitList(savedList, appliedPromoCode)
            } else {
                db.tvSavedHeader.visibility = View.GONE
                db.rvSavedVouchers.visibility = View.GONE
            }

            if (otherList.isNotEmpty()) {
                db.tvOtherHeader.visibility = View.VISIBLE
                db.rvOtherPromos.visibility = View.VISIBLE
                otherAdapter.submitList(otherList, appliedPromoCode)
            } else {
                db.tvOtherHeader.visibility = View.GONE
                db.rvOtherPromos.visibility = View.GONE
            }

            db.tvEmptyPicker.visibility = if (savedList.isEmpty() && otherList.isEmpty()) {
                View.VISIBLE
            } else {
                View.GONE
            }
        }

        fun refreshPicker() {
            db.progressPicker.visibility = View.VISIBLE
            lifecycleScope.launch {
                customerRepository.getVoucherOverview()
                    .onSuccess { fresh ->
                        latestVoucherOverview = fresh
                        isVoucherOverviewLoaded = true
                        db.progressPicker.visibility = View.GONE
                        renderVoucherCard()
                        renderPicker(fresh)
                    }
                    .onFailure {
                        isVoucherOverviewLoaded = true
                        db.progressPicker.visibility = View.GONE
                        renderVoucherCard()
                        Toast.makeText(this@CreateBookingActivity, it.message, Toast.LENGTH_SHORT).show()
                    }
            }
        }
        refreshPickerCallback = ::refreshPicker

        // Show cached state first, then refresh from Firestore so used/saved state is always accurate
        renderPicker(latestVoucherOverview)
        refreshPicker()

        dialog.show()
    }

    private fun showClaimRequiredDialog(promo: Promotion, onSaved: () -> Unit) {
        val code = promo.code.trim().uppercase()
        AlertDialog.Builder(this)
            .setTitle("Chưa nhận mã ưu đãi")
            .setMessage(
                "Bạn chưa lưu mã $code vào mục Voucher.\n" +
                    "Vui lòng nhận/lưu mã trước khi sử dụng cho đơn đặt dịch vụ này."
            )
            .setNegativeButton("Để sau", null)
            .setPositiveButton("Nhận mã ngay") { _, _ ->
                lifecycleScope.launch {
                    customerRepository.savePromotion(code)
                        .onSuccess {
                            Toast.makeText(
                                this@CreateBookingActivity,
                                "Đã lưu mã $code vào Voucher! Bây giờ bạn có thể chọn để áp dụng.",
                                Toast.LENGTH_SHORT
                            ).show()
                            onSaved()
                        }
                        .onFailure {
                            Toast.makeText(this@CreateBookingActivity, it.message, Toast.LENGTH_LONG).show()
                        }
                }
            }
            .show()
    }

    private fun showDateTimePicker() {
        val now = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, year, month, day ->
                TimePickerDialog(
                    this,
                    { _, hour, minute ->
                        scheduledCalendar = Calendar.getInstance().apply {
                            set(year, month, day, hour, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        binding.btnPickDateTime.text =
                            "Lịch hẹn: ${FormatUtils.formatDateTime(scheduledCalendar!!.time)}"
                    },
                    now.get(Calendar.HOUR_OF_DAY) + 1,
                    0,
                    true
                ).show()
            },
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH),
            now.get(Calendar.DAY_OF_MONTH)
        ).apply {
            datePicker.minDate = System.currentTimeMillis()
        }.show()
    }

    private fun renderAddress() {
        val a = selectedAddress
        binding.tvSelectedAddress.text = if (a == null) {
            "Chưa chọn địa chỉ. Nhấn để chọn hoặc thêm mới."
        } else {
            "${a.label} • ${a.recipientName} (${a.phone})\n${a.fullAddress}"
        }
    }

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    customerViewModel.addressesState.collect { state ->
                        if (state is UiState.Success && selectedAddress == null) {
                            val defaultAddr = state.data.firstOrNull { it.isDefault } ?: state.data.firstOrNull()
                            if (defaultAddr != null) {
                                selectedAddress = AddressSnapshot(
                                    label = defaultAddr.label,
                                    recipientName = defaultAddr.recipientName,
                                    phone = defaultAddr.phone,
                                    fullAddress = defaultAddr.fullAddress
                                )
                                renderAddress()
                            }
                        }
                    }
                }
                launch {
                    customerViewModel.voucherOverviewState.collect { state ->
                        when (state) {
                            is UiState.Success -> {
                                latestVoucherOverview = state.data
                                isVoucherOverviewLoaded = true
                                val appliedNormalized = appliedPromoCode.trim().uppercase()
                                if (appliedNormalized.isNotBlank() &&
                                    (state.data.usedPromoCodes.contains(appliedNormalized) ||
                                        !state.data.savedPromoCodes.contains(appliedNormalized))
                                ) {
                                    clearAppliedPromo()
                                }
                                renderVoucherCard()
                            }
                            is UiState.Error -> {
                                isVoucherOverviewLoaded = true
                                renderVoucherCard()
                            }
                            else -> Unit
                        }
                    }
                }
                launch {
                    bookingViewModel.createBookingState.collect { state ->
                        when (state) {
                            is UiState.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                                binding.btnSubmitBooking.isEnabled = false
                            }
                            is UiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                binding.btnSubmitBooking.isEnabled = true
                                Toast.makeText(
                                    this@CreateBookingActivity,
                                    "Đã gửi yêu cầu đặt dịch vụ!",
                                    Toast.LENGTH_SHORT
                                ).show()
                                startActivity(Intent(this@CreateBookingActivity, BookingDetailActivity::class.java).apply {
                                    putExtra(Constants.EXTRA_BOOKING_ID, state.data)
                                })
                                finish()
                            }
                            is UiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.btnSubmitBooking.isEnabled = true
                                Toast.makeText(this@CreateBookingActivity, state.message, Toast.LENGTH_LONG).show()
                                if (appliedPromoCode.isNotBlank()) {
                                    customerViewModel.loadVoucherOverview()
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}
