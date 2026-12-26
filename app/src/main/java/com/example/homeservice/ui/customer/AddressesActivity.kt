package com.example.homeservice.ui.customer

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.data.model.Address
import com.example.homeservice.databinding.ActivityAddressesBinding
import com.example.homeservice.databinding.DialogAddressBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.UiState
import com.example.homeservice.utils.Validators
import com.example.homeservice.viewmodel.CustomerViewModel
import kotlinx.coroutines.launch

class AddressesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddressesBinding
    private val viewModel: CustomerViewModel by viewModels()
    private lateinit var adapter: AddressAdapter
    private var selectMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddressesBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        selectMode = intent.getBooleanExtra(Constants.EXTRA_SELECT_ADDRESS_MODE, false)
        binding.toolbar.title = if (selectMode) "Chọn địa chỉ" else "Địa chỉ sử dụng dịch vụ"
        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = AddressAdapter(
            selectMode = selectMode,
            onSelect = { address ->
                setResult(
                    Activity.RESULT_OK,
                    Intent().apply {
                        putExtra(Constants.EXTRA_SELECTED_ADDRESS_ID, address.id)
                        putExtra("label", address.label)
                        putExtra("recipientName", address.recipientName)
                        putExtra("phone", address.phone)
                        putExtra("fullAddress", address.fullAddress)
                    }
                )
                finish()
            },
            onEdit = { address -> showAddressDialog(address) },
            onDelete = { address -> confirmDelete(address) }
        )

        binding.rvAddresses.layoutManager = LinearLayoutManager(this)
        binding.rvAddresses.adapter = adapter

        binding.fabAddAddress.setOnClickListener { showAddressDialog(null) }

        observeState()
        viewModel.loadAddresses()
    }

    private fun showAddressDialog(existing: Address?) {
        val dialogBinding = DialogAddressBinding.inflate(LayoutInflater.from(this))
        if (existing != null) {
            dialogBinding.etLabel.setText(existing.label)
            dialogBinding.etRecipientName.setText(existing.recipientName)
            dialogBinding.etPhone.setText(existing.phone)
            dialogBinding.etFullAddress.setText(existing.fullAddress)
            dialogBinding.cbDefault.isChecked = existing.isDefault
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Thêm địa chỉ mới" else "Sửa địa chỉ")
            .setView(dialogBinding.root)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val label = dialogBinding.etLabel.text?.toString().orEmpty().trim()
                val recipient = dialogBinding.etRecipientName.text?.toString().orEmpty().trim()
                val phone = dialogBinding.etPhone.text?.toString().orEmpty().trim()
                val fullAddress = dialogBinding.etFullAddress.text?.toString().orEmpty().trim()

                if (label.isEmpty() || recipient.isEmpty() || fullAddress.isEmpty()) {
                    Toast.makeText(this, "Vui lòng điền đầy đủ thông tin địa chỉ.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (!Validators.isValidPhone(phone)) {
                    Toast.makeText(this, "Số điện thoại không hợp lệ.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val target = (existing ?: Address()).copy(
                    label = label,
                    recipientName = recipient,
                    phone = phone,
                    fullAddress = fullAddress,
                    isDefault = dialogBinding.cbDefault.isChecked
                )
                viewModel.saveAddress(target)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun confirmDelete(address: Address) {
        AlertDialog.Builder(this)
            .setTitle("Xóa địa chỉ")
            .setMessage("Bạn có chắc muốn xóa địa chỉ \"${address.label}\"?")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa") { _, _ -> viewModel.deleteAddress(address.id) }
            .show()
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.addressesState.collect { state ->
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
                                adapter.submitList(emptyList())
                            }
                            is UiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.tvEmpty.text = state.message
                                binding.tvEmpty.visibility = View.VISIBLE
                            }
                            else -> Unit
                        }
                    }
                }
                launch {
                    viewModel.addressActionState.collect { state ->
                        when (state) {
                            is UiState.Success -> {
                                Toast.makeText(this@AddressesActivity, "Đã lưu thay đổi địa chỉ.", Toast.LENGTH_SHORT).show()
                                viewModel.resetAddressActionState()
                            }
                            is UiState.Error -> {
                                Toast.makeText(this@AddressesActivity, state.message, Toast.LENGTH_LONG).show()
                                viewModel.resetAddressActionState()
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}
