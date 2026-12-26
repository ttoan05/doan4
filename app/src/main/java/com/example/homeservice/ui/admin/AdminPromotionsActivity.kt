package com.example.homeservice.ui.admin

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.data.model.Promotion
import com.example.homeservice.databinding.ActivityAdminPromotionsBinding
import com.example.homeservice.databinding.DialogAdminPromotionBinding
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

class AdminPromotionsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminPromotionsBinding
    private val viewModel: AdminViewModel by viewModels()
    private lateinit var adapter: AdminPromotionAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminPromotionsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = AdminPromotionAdapter(
            onToggle = { promo, active -> viewModel.togglePromotionActive(promo, active) },
            onEdit = { promo -> showPromoDialog(promo) },
            onDelete = { promo ->
                AlertDialog.Builder(this)
                    .setTitle("Xóa mã ${promo.code}?")
                    .setMessage("Thao tác này không thể hoàn tác.")
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Xóa") { _, _ -> viewModel.deletePromotion(promo) }
                    .show()
            }
        )
        binding.rvPromotions.layoutManager = LinearLayoutManager(this)
        binding.rvPromotions.adapter = adapter

        binding.fabAdd.setOnClickListener { showPromoDialog(null) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.promotionsState.collect { state ->
                        when (state) {
                            is UiState.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                                binding.tvEmpty.visibility = View.GONE
                            }
                            is UiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                binding.tvEmpty.visibility = View.GONE
                                adapter.submitList(state.data)
                            }
                            is UiState.Empty -> {
                                binding.progressBar.visibility = View.GONE
                                binding.tvEmpty.visibility = View.VISIBLE
                                binding.tvEmpty.text = "Chưa có mã khuyến mãi nào."
                                adapter.submitList(emptyList())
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
                    viewModel.actionMessage.collect { event ->
                        event?.let { (_, msg) ->
                            Toast.makeText(this@AdminPromotionsActivity, msg, Toast.LENGTH_SHORT).show()
                            viewModel.clearActionMessage()
                        }
                    }
                }
            }
        }

        viewModel.loadPromotions()
    }

    private fun showPromoDialog(existing: Promotion?) {
        val db = DialogAdminPromotionBinding.inflate(layoutInflater)
        if (existing != null) {
            db.etCode.setText(existing.code)
            db.etTitle.setText(existing.title)
            db.etDescription.setText(existing.description)
            if (existing.discountType == "FIXED") db.rbFixed.isChecked = true else db.rbPercent.isChecked = true
            db.etDiscountValue.setText(existing.discountValue.toLong().toString())
            db.switchActive.isChecked = existing.isActive
        }

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Thêm mã khuyến mãi" else "Sửa mã khuyến mãi")
            .setView(db.root)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                val code = db.etCode.text?.toString()?.trim()?.uppercase().orEmpty()
                val title = db.etTitle.text?.toString()?.trim().orEmpty()
                val value = db.etDiscountValue.text?.toString()?.toDoubleOrNull()
                val type = if (db.rbFixed.isChecked) "FIXED" else "PERCENT"
                if (code.isEmpty() || title.isEmpty() || value == null || value <= 0) {
                    Toast.makeText(this, "Vui lòng nhập đầy đủ mã, tiêu đề và giá trị giảm > 0.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (type == "PERCENT" && value > 100) {
                    Toast.makeText(this, "Phần trăm giảm không được vượt quá 100%.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val model = (existing ?: Promotion()).copy(
                    code = code,
                    title = title,
                    description = db.etDescription.text?.toString().orEmpty(),
                    discountType = type,
                    discountValue = value,
                    isActive = db.switchActive.isChecked
                )
                viewModel.savePromotion(model)
            }
            .show()
    }
}
