package com.example.homeservice.ui.admin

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
import androidx.lifecycle.lifecycleScope
import com.example.homeservice.data.model.User
import com.example.homeservice.data.remote.CloudinaryUploadSource
import com.example.homeservice.data.repository.AuthRepository
import com.example.homeservice.data.repository.CustomerRepository
import com.example.homeservice.databinding.DialogChangePasswordBinding
import com.example.homeservice.databinding.DialogEditProfileBinding
import com.example.homeservice.databinding.FragmentAdminManageBinding
import com.example.homeservice.ui.auth.AuthNavigator
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.ImageLoader
import com.example.homeservice.utils.Validators
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.launch

class AdminManageFragment : Fragment() {

    private var _binding: FragmentAdminManageBinding? = null
    private val binding get() = _binding!!
    private val mainActivity get() = requireActivity() as AdminMainActivity
    private val authRepository = AuthRepository()
    private val userRepository = CustomerRepository()
    private val cloudinaryUploader = CloudinaryUploadSource()

    private var currentUser: User? = null
    private var activeEditDialog: BottomSheetDialog? = null
    private var activeEditBinding: DialogEditProfileBinding? = null

    private val pickAvatarLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        uploadAvatar(uri)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminManageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvHeaderName.text = mainActivity.adminFullName
        binding.tvEmail.text = mainActivity.adminEmail
        binding.tvAvatarInitial.text = mainActivity.adminFullName.trim().firstOrNull()?.uppercase() ?: "A"

        binding.layoutAvatarPicker.setOnClickListener {
            pickAvatarLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        val openEdit = View.OnClickListener { showEditProfileDialog() }
        binding.cardProfileHeader.setOnClickListener(openEdit)
        binding.btnHeaderEdit.setOnClickListener(openEdit)
        binding.rowEditProfile.setOnClickListener(openEdit)

        binding.rowCatalog.setOnClickListener {
            startActivity(Intent(requireContext(), AdminCatalogActivity::class.java))
        }
        binding.rowPromotions.setOnClickListener {
            startActivity(Intent(requireContext(), AdminPromotionsActivity::class.java))
        }
        binding.rowSupport.setOnClickListener {
            startActivity(Intent(requireContext(), AdminSupportActivity::class.java))
        }
        binding.rowReviews.setOnClickListener {
            startActivity(Intent(requireContext(), AdminReviewsActivity::class.java))
        }
        binding.rowLogs.setOnClickListener {
            startActivity(Intent(requireContext(), AdminLogsActivity::class.java))
        }
        binding.rowChangePassword.setOnClickListener {
            showChangePasswordDialog()
        }
        binding.rowLogout.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc muốn đăng xuất khỏi tài khoản Admin?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Đăng xuất") { _, _ ->
                    authRepository.logout()
                    AuthNavigator.goToLogin(requireActivity())
                }
                .show()
        }

        loadCurrentUser()
    }

    private fun loadCurrentUser() {
        viewLifecycleOwner.lifecycleScope.launch {
            userRepository.getCurrentUser()
                .onSuccess { user ->
                    currentUser = user
                    bindUserHeader(user)
                    activeEditBinding?.let { bindDialogAvatar(it, user) }
                    mainActivity.updateAdminDisplayInfo(user.fullName, user.email)
                }
        }
    }

    private fun bindUserHeader(user: User) {
        val name = user.fullName.ifBlank { "Admin" }
        binding.tvHeaderName.text = name
        binding.tvEmail.text = user.email
        binding.tvAvatarInitial.text = name.trim().firstOrNull()?.uppercase() ?: "A"
        ImageLoader.load(
            imageView = binding.ivAvatar,
            url = user.avatarUrl,
            fallbackRes = null,
            maxSizePx = 300,
            fallbackView = binding.tvAvatarInitial
        )
        binding.tvProfileSummary.text = if (user.phone.isNotBlank()) {
            "$name · ${user.phone}"
        } else {
            "Họ tên, số điện thoại, ảnh đại diện"
        }
    }

    private fun bindDialogAvatar(db: DialogEditProfileBinding, user: User) {
        val name = user.fullName.ifBlank { "Admin" }
        db.tvDialogAvatarInitial.text = name.trim().firstOrNull()?.uppercase() ?: "A"
        ImageLoader.load(
            imageView = db.ivDialogAvatar,
            url = user.avatarUrl,
            fallbackRes = null,
            maxSizePx = 300,
            fallbackView = db.tvDialogAvatarInitial
        )
    }

    private fun showEditProfileDialog() {
        val user = currentUser
        if (user == null) {
            Toast.makeText(requireContext(), "Đang tải thông tin tài khoản, vui lòng thử lại.", Toast.LENGTH_SHORT).show()
            loadCurrentUser()
            return
        }

        val dialog = BottomSheetDialog(requireContext())
        val db = DialogEditProfileBinding.inflate(layoutInflater)
        dialog.setContentView(db.root)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true

        activeEditDialog = dialog
        activeEditBinding = db

        db.tvDialogTitle.text = "Thông tin cá nhân Admin"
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
            if (phone.isNotBlank() && !Validators.isValidPhone(phone)) {
                db.tilPhone.error = "Số điện thoại không hợp lệ"
                valid = false
            }
            if (!valid) return@setOnClickListener

            db.btnSave.isEnabled = false
            db.progressDialog.visibility = View.VISIBLE
            viewLifecycleOwner.lifecycleScope.launch {
                userRepository.updateProfile(fullName, phone)
                    .onSuccess {
                        Toast.makeText(requireContext(), "Đã cập nhật hồ sơ Admin!", Toast.LENGTH_SHORT).show()
                        loadCurrentUser()
                        dialog.dismiss()
                    }
                    .onFailure {
                        db.btnSave.isEnabled = true
                        db.progressDialog.visibility = View.GONE
                        Toast.makeText(requireContext(), it.message ?: "Không thể cập nhật hồ sơ.", Toast.LENGTH_LONG).show()
                    }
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

    private fun uploadAvatar(imageUri: android.net.Uri) {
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
                userRepository.updateAvatar(secureUrl)
                    .onSuccess {
                        Toast.makeText(requireContext(), "Đã cập nhật ảnh đại diện!", Toast.LENGTH_SHORT).show()
                        loadCurrentUser()
                    }
                    .onFailure { err ->
                        Toast.makeText(requireContext(), err.message ?: "Không thể lưu ảnh đại diện.", Toast.LENGTH_LONG).show()
                    }
            }.onFailure { err ->
                Toast.makeText(
                    requireContext(),
                    err.message ?: "Không thể tải ảnh đại diện.",
                    Toast.LENGTH_LONG
                ).show()
            }
            binding.layoutAvatarPicker.isEnabled = true
            activeEditBinding?.let {
                it.progressDialog.visibility = View.GONE
                it.layoutDialogAvatarPicker.isEnabled = true
                it.btnSave.isEnabled = true
            }
        }
    }

    private fun showChangePasswordDialog() {
        val db = DialogChangePasswordBinding.inflate(layoutInflater)
        AlertDialog.Builder(requireContext())
            .setTitle("Đổi mật khẩu Admin")
            .setView(db.root)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Cập nhật") { _, _ ->
                val current = db.etCurrentPassword.text?.toString().orEmpty()
                val newPass = db.etNewPassword.text?.toString().orEmpty()
                val confirm = db.etConfirmNewPassword.text?.toString().orEmpty()
                if (current.isBlank() || newPass.length < 6) {
                    Toast.makeText(requireContext(), "Mật khẩu mới tối thiểu 6 ký tự.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (newPass != confirm) {
                    Toast.makeText(requireContext(), "Xác nhận mật khẩu không khớp.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                viewLifecycleOwner.lifecycleScope.launch {
                    authRepository.changePassword(current, newPass)
                        .onSuccess {
                            Toast.makeText(requireContext(), "Đã đổi mật khẩu thành công.", Toast.LENGTH_SHORT).show()
                        }
                        .onFailure {
                            Toast.makeText(requireContext(), it.message ?: "Không thể đổi mật khẩu.", Toast.LENGTH_LONG).show()
                        }
                }
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        activeEditDialog?.dismiss()
        activeEditDialog = null
        activeEditBinding = null
        _binding = null
    }
}
