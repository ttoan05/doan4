package com.example.homeservice.ui.customer

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.homeservice.data.model.User
import com.example.homeservice.data.remote.CloudinaryUploadSource
import com.example.homeservice.data.repository.AuthRepository
import com.example.homeservice.databinding.DialogChangePasswordBinding
import com.example.homeservice.databinding.DialogEditProfileBinding
import com.example.homeservice.databinding.FragmentCustomerProfileBinding
import com.example.homeservice.ui.auth.AuthNavigator
import com.example.homeservice.ui.common.ConversationsActivity
import com.example.homeservice.ui.common.NotificationsActivity
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.ImageLoader
import com.example.homeservice.utils.UiState
import com.example.homeservice.utils.Validators
import com.example.homeservice.viewmodel.AuthViewModel
import com.example.homeservice.viewmodel.CustomerViewModel
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.launch

class CustomerProfileFragment : Fragment() {

    private var _binding: FragmentCustomerProfileBinding? = null
    private val binding get() = _binding!!
    private val customerViewModel: CustomerViewModel by viewModels()
    private val authViewModel: AuthViewModel by viewModels()
    private val authRepository = AuthRepository()
    private val cloudinaryUploader = CloudinaryUploadSource()

    private var currentUser: User? = null
    private var activeEditDialog: BottomSheetDialog? = null
    private var activeEditBinding: DialogEditProfileBinding? = null
    private var dismissOnSaveSuccess = false

    private val pickAvatarLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        uploadAvatar(uri)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCustomerProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.layoutAvatarPicker.setOnClickListener {
            pickAvatarLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        val openEdit = View.OnClickListener { showEditProfileDialog() }
        binding.cardProfileHeader.setOnClickListener(openEdit)
        binding.btnHeaderEdit.setOnClickListener(openEdit)
        binding.btnEditProfile.setOnClickListener(openEdit)

        binding.btnManageAddresses.setOnClickListener {
            startActivity(Intent(requireContext(), AddressesActivity::class.java))
        }

        binding.btnNotifications.setOnClickListener {
            startActivity(Intent(requireContext(), NotificationsActivity::class.java))
        }

        binding.btnConversations.setOnClickListener {
            startActivity(Intent(requireContext(), ConversationsActivity::class.java))
        }

        binding.btnFavorites.setOnClickListener {
            startActivity(Intent(requireContext(), FavoritesActivity::class.java))
        }

        binding.btnVouchers.setOnClickListener {
            startActivity(Intent(requireContext(), VouchersActivity::class.java))
        }

        binding.btnChangePassword.setOnClickListener {
            showChangePasswordDialog()
        }

        binding.btnLogout.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc muốn đăng xuất khỏi tài khoản?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Đăng xuất") { _, _ ->
                    authViewModel.logout()
                    AuthNavigator.goToLogin(requireActivity())
                }
                .show()
        }

        observeState()
        customerViewModel.loadCurrentUser()
    }

    override fun onResume() {
        super.onResume()
        customerViewModel.loadVoucherOverview()
    }

    private fun showEditProfileDialog() {
        val user = currentUser
        if (user == null) {
            Toast.makeText(requireContext(), "Đang tải thông tin tài khoản, vui lòng thử lại.", Toast.LENGTH_SHORT).show()
            customerViewModel.loadCurrentUser()
            return
        }

        val dialog = BottomSheetDialog(requireContext())
        val db = DialogEditProfileBinding.inflate(layoutInflater)
        dialog.setContentView(db.root)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true

        activeEditDialog = dialog
        activeEditBinding = db

        db.tvDialogTitle.text = "Thông tin cá nhân"
        bindDialogAvatar(db, user)
        db.tvDialogEmail.text = user.email
        db.etFullName.setText(user.fullName)
        db.etPhone.setText(user.phone)

        db.layoutDialogAvatarPicker.setOnClickListener {
            pickAvatarLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        db.btnClose.setOnClickListener { dialog.dismiss() }
        db.btnCancel.setOnClickListener { dialog.dismiss() }

        db.btnSave.setOnClickListener {
            val fullName = db.etFullName.text?.toString().orEmpty()
            val phone = db.etPhone.text?.toString().orEmpty()
            db.tilFullName.error = null
            db.tilPhone.error = null

            var valid = true
            if (!Validators.isValidName(fullName)) {
                db.tilFullName.error = "Họ tên tối thiểu 2 ký tự"
                valid = false
            }
            if (!Validators.isValidPhone(phone)) {
                db.tilPhone.error = "Số điện thoại không hợp lệ"
                valid = false
            }
            if (valid) {
                dismissOnSaveSuccess = true
                customerViewModel.updateProfile(fullName, phone)
            }
        }

        dialog.setOnDismissListener {
            if (activeEditDialog === dialog) {
                activeEditDialog = null
                activeEditBinding = null
            }
        }
        dialog.show()
    }

    private fun bindDialogAvatar(db: DialogEditProfileBinding, user: User) {
        val name = user.fullName.ifBlank { "Khách hàng" }
        db.tvDialogAvatarInitial.text = name.trim().firstOrNull()?.uppercase() ?: "U"
        ImageLoader.load(
            imageView = db.ivDialogAvatar,
            url = user.avatarUrl,
            fallbackRes = null,
            maxSizePx = 300,
            fallbackView = db.tvDialogAvatarInitial
        )
    }

    private fun showChangePasswordDialog() {
        val dBinding = DialogChangePasswordBinding.inflate(LayoutInflater.from(requireContext()))
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle("Đổi mật khẩu")
            .setView(dBinding.root)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Cập nhật", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val current = dBinding.etCurrentPassword.text?.toString().orEmpty()
                val newPass = dBinding.etNewPassword.text?.toString().orEmpty()
                val confirm = dBinding.etConfirmNewPassword.text?.toString().orEmpty()

                if (current.isEmpty()) {
                    Toast.makeText(requireContext(), "Nhập mật khẩu hiện tại.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (!Validators.isValidPassword(newPass)) {
                    Toast.makeText(requireContext(), "Mật khẩu mới tối thiểu 6 ký tự.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (confirm != newPass) {
                    Toast.makeText(requireContext(), "Xác nhận mật khẩu không khớp.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                viewLifecycleOwner.lifecycleScope.launch {
                    authRepository.changePassword(current, newPass)
                        .onSuccess {
                            Toast.makeText(requireContext(), "Đã đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show()
                            dialog.dismiss()
                        }
                        .onFailure {
                            Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show()
                        }
                }
            }
        }
        dialog.show()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    customerViewModel.userState.collect { state ->
                        when (state) {
                            is UiState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is UiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                currentUser = state.data
                                val name = state.data.fullName.ifBlank { "Khách hàng" }
                                binding.tvHeaderName.text = name
                                binding.tvAvatarInitial.text = name.trim().firstOrNull()?.uppercase() ?: "U"
                                ImageLoader.load(
                                    imageView = binding.ivAvatar,
                                    url = state.data.avatarUrl,
                                    fallbackRes = null,
                                    maxSizePx = 300,
                                    fallbackView = binding.tvAvatarInitial
                                )
                                binding.tvEmail.text = state.data.email
                                binding.tvProfileSummary.text = if (state.data.phone.isNotBlank()) {
                                    "$name · ${state.data.phone}"
                                } else {
                                    "Họ tên, số điện thoại, ảnh đại diện"
                                }
                                activeEditBinding?.let { bindDialogAvatar(it, state.data) }
                            }
                            is UiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                Toast.makeText(requireContext(), state.message, Toast.LENGTH_SHORT).show()
                            }
                            else -> Unit
                        }
                    }
                }
                launch {
                    customerViewModel.voucherOverviewState.collect { state ->
                        if (state is UiState.Success) {
                            val savedCount = state.data.savedVouchers.size
                            binding.tvVoucherSubtitle.text = if (savedCount > 0) {
                                "Đang có $savedCount voucher khả dụng"
                            } else {
                                "Mã ưu đãi đã lưu và lịch sử sử dụng"
                            }
                        }
                    }
                }
                launch {
                    customerViewModel.profileActionState.collect { state ->
                        when (state) {
                            is UiState.Loading -> {
                                activeEditBinding?.let {
                                    it.btnSave.isEnabled = false
                                    it.progressDialog.visibility = View.VISIBLE
                                }
                            }
                            is UiState.Success -> {
                                activeEditBinding?.let {
                                    it.btnSave.isEnabled = true
                                    it.progressDialog.visibility = View.GONE
                                }
                                Toast.makeText(requireContext(), "Đã cập nhật hồ sơ!", Toast.LENGTH_SHORT).show()
                                if (dismissOnSaveSuccess) {
                                    dismissOnSaveSuccess = false
                                    activeEditDialog?.dismiss()
                                }
                                customerViewModel.resetProfileActionState()
                            }
                            is UiState.Error -> {
                                dismissOnSaveSuccess = false
                                activeEditBinding?.let {
                                    it.btnSave.isEnabled = true
                                    it.progressDialog.visibility = View.GONE
                                }
                                Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                                customerViewModel.resetProfileActionState()
                            }
                            else -> {
                                activeEditBinding?.let {
                                    it.btnSave.isEnabled = true
                                    it.progressDialog.visibility = View.GONE
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun uploadAvatar(imageUri: android.net.Uri) {
        binding.progressBar.visibility = View.VISIBLE
        binding.layoutAvatarPicker.isEnabled = false
        activeEditBinding?.let {
            it.progressDialog.visibility = View.VISIBLE
            it.layoutDialogAvatarPicker.isEnabled = false
            it.btnSave.isEnabled = false
        }
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching {
                cloudinaryUploader.uploadImage(
                    context = requireContext().applicationContext,
                    imageUri = imageUri,
                    folder = Constants.CLOUDINARY_FOLDER_AVATARS,
                    maxDimensionPx = 640
                )
            }.onSuccess { secureUrl ->
                binding.layoutAvatarPicker.isEnabled = true
                activeEditBinding?.let {
                    it.layoutDialogAvatarPicker.isEnabled = true
                    it.btnSave.isEnabled = true
                }
                customerViewModel.updateAvatar(secureUrl)
            }.onFailure { err ->
                binding.progressBar.visibility = View.GONE
                binding.layoutAvatarPicker.isEnabled = true
                activeEditBinding?.let {
                    it.progressDialog.visibility = View.GONE
                    it.layoutDialogAvatarPicker.isEnabled = true
                    it.btnSave.isEnabled = true
                }
                Toast.makeText(
                    requireContext(),
                    err.message ?: "Không thể tải ảnh đại diện.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        activeEditDialog?.dismiss()
        activeEditDialog = null
        activeEditBinding = null
        _binding = null
    }
}
