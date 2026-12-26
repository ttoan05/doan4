package com.example.homeservice.ui.customer

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.data.model.Promotion
import com.example.homeservice.data.model.VoucherOverview
import com.example.homeservice.databinding.ActivityVouchersBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.EdgeToEdgeUtils
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.CustomerViewModel
import kotlinx.coroutines.launch

class VouchersActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVouchersBinding
    private val viewModel: CustomerViewModel by viewModels()

    private lateinit var availableAdapter: VoucherAdapter
    private lateinit var usedAdapter: VoucherAdapter
    private var currentOverview: VoucherOverview = VoucherOverview()
    private var showingUsedTab = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVouchersBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        binding.toolbar.setNavigationOnClickListener { finish() }

        availableAdapter = VoucherAdapter(
            isUsedMode = false,
            actionLabel = "Dùng ngay",
            onClick = { promo -> showDetail(promo, isUsed = false) },
            onActionClick = { openServicesToUseVoucher() }
        )

        usedAdapter = VoucherAdapter(
            isUsedMode = true,
            onClick = { promo -> showDetail(promo, isUsed = true) }
        )

        binding.rvVouchers.layoutManager = LinearLayoutManager(this)
        binding.rvVouchers.adapter = availableAdapter

        binding.chipGroupTab.setOnCheckedStateChangeListener { _, checkedIds ->
            showingUsedTab = checkedIds.contains(binding.chipUsed.id)
            renderCurrentTab()
        }

        observeData()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadVoucherOverview()
    }

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.voucherOverviewState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.layoutEmpty.visibility = View.GONE
                        }
                        is UiState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            currentOverview = state.data
                            binding.chipAvailable.text = "Có thể dùng (${currentOverview.savedVouchers.size})"
                            binding.chipUsed.text = "Đã sử dụng (${currentOverview.usedPromotions.size})"
                            renderCurrentTab()
                        }
                        is UiState.Error -> {
                            binding.progressBar.visibility = View.GONE
                            binding.layoutEmpty.visibility = View.VISIBLE
                            binding.tvEmptyTitle.text = "Không thể tải voucher"
                            binding.tvEmptyMessage.text = state.message
                            Toast.makeText(this@VouchersActivity, state.message, Toast.LENGTH_SHORT).show()
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun renderCurrentTab() {
        if (showingUsedTab) {
            binding.rvVouchers.adapter = usedAdapter
            val list = currentOverview.usedPromotions
            usedAdapter.submitList(list)
            if (list.isEmpty()) {
                binding.layoutEmpty.visibility = View.VISIBLE
                binding.tvEmptyTitle.text = "Chưa có mã nào đã sử dụng"
                binding.tvEmptyMessage.text = "Các mã khuyến mãi bạn đã áp dụng khi đặt dịch vụ sẽ hiển thị tại đây."
            } else {
                binding.layoutEmpty.visibility = View.GONE
            }
        } else {
            binding.rvVouchers.adapter = availableAdapter
            val list = currentOverview.savedVouchers
            availableAdapter.submitList(list)
            if (list.isEmpty()) {
                binding.layoutEmpty.visibility = View.VISIBLE
                binding.tvEmptyTitle.text = "Chưa có voucher khả dụng"
                binding.tvEmptyMessage.text = "Hãy quay lại Trang chủ mục Ưu đãi đang diễn ra và nhấn Lưu mã để thêm vào đây."
            } else {
                binding.layoutEmpty.visibility = View.GONE
            }
        }
    }

    private fun showDetail(promo: Promotion, isUsed: Boolean) {
        PromotionDetailDialog.show(
            context = this,
            promo = promo,
            isSaved = !isUsed,
            isUsed = isUsed,
            primaryLabelOverride = if (!isUsed) "Chọn dịch vụ để dùng" else null,
            onPrimaryAction = { openServicesToUseVoucher() }
        )
    }

    private fun openServicesToUseVoucher() {
        Toast.makeText(this, "Chọn dịch vụ và bấm \"Chọn ưu đãi\" ở bước đặt lịch.", Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, CustomerMainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(Constants.EXTRA_OPEN_SERVICES_TAB, true)
        })
        finish()
    }
}
