package com.example.homeservice.ui.provider

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.homeservice.R
import com.example.homeservice.data.model.ProviderProfile
import com.example.homeservice.data.model.ServiceItem
import com.example.homeservice.data.model.User
import com.example.homeservice.data.remote.CloudinaryUploadSource
import com.example.homeservice.data.repository.AuthRepository
import com.example.homeservice.databinding.DialogChangePasswordBinding
import com.example.homeservice.databinding.DialogEditProviderProfileBinding
import com.example.homeservice.databinding.FragmentProviderProfileBinding
import com.example.homeservice.ui.auth.AuthNavigator
import com.example.homeservice.ui.common.ConversationsActivity
import com.example.homeservice.ui.common.NotificationsActivity
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.ImageLoader
import com.example.homeservice.utils.UiState
import com.example.homeservice.utils.Validators
import com.example.homeservice.viewmodel.AuthViewModel
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch

class ProviderProfileFragment : Fragment() {

    private var _binding: FragmentProviderProfileBinding? = null
    private val binding get() = _binding!!
    private val mainActivity get() = requireActivity() as ProviderMainActivity
    private val authViewModel: AuthViewModel by viewModels()
    private val authRepository = AuthRepository()
    private val cloudinaryUploader = CloudinaryUploadSource()

    private val pickAvatarLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        uploadAvatar(uri)
    }

    private var currentUser: User? = null
    private var currentProfile: ProviderProfile? = null
    private var allServices: List<ServiceItem> = emptyList()
    private var isBindingToggle = false

    private var activeEditDialog: BottomSheetDialog? = null
    private var activeEditBinding: DialogEditProviderProfileBinding? = null
    private var activeSelectedServiceIds = linkedSetOf<String>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProviderProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.layoutAvatarPicker.setOnClickListener {
            pickAvatarLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        val openEdit = View.OnClickListener { showEditProviderProfileDialog() }
        binding.cardProfileHeader.setOnClickListener(openEdit)
        binding.btnHeaderEdit.setOnClickListener(openEdit)
        binding.btnEditProfile.setOnClickListener(openEdit)

        binding.switchAvailability.setOnCheckedChangeListener { _, isChecked ->
            if (!isBindingToggle) {
                mainActivity.providerViewModel.toggleAvailability(isChecked)
                binding.tvAvailabilityTitle.text =
                    getString(if (isChecked) R.string.provider_online else R.string.provider_offline)
            }
        }

        binding.btnReviews.setOnClickListener {
            startActivity(Intent(requireContext(), ProviderReviewsActivity::class.java))
        }
        binding.btnConversations.setOnClickListener {
            startActivity(Intent(requireContext(), ConversationsActivity::class.java))
        }
        binding.btnNotifications.setOnClickListener {
            startActivity(Intent(requireContext(), NotificationsActivity::class.java).apply {
                putExtra(Constants.EXTRA_ROLE, Constants.ROLE_PROVIDER)
            })
        }
        binding.btnChangePassword.setOnClickListener { showChangePasswordDialog() }

        binding.btnLogout.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc muốn đăng xuất khỏi tài khoản thợ?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Đăng xuất") { _, _ ->
                    authViewModel.logout()
                    AuthNavigator.goToLogin(requireActivity())
                }
                .show()
        }

        observeState()
        mainActivity.providerViewModel.loadProfileAndServices()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    mainActivity.providerViewModel.profileState.collect { state ->
                        when (state) {
                            is UiState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is UiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                val (user, profile) = state.data
                                currentUser = user
                                currentProfile = profile
                                val name = user.fullName.ifBlank { "Thợ HomeService" }
                                binding.tvHeaderName.text = name
                                binding.tvAvatarInitial.text = name.trim().firstOrNull()?.uppercase() ?: "T"
                                ImageLoader.load(
                                    imageView = binding.ivAvatar,
                                    url = user.avatarUrl,
                                    fallbackRes = null,
                                    maxSizePx = 300,
                                    fallbackView = binding.tvAvatarInitial
                                )
                                binding.tvEmail.text = user.email
                                binding.tvRatingPill.text =
                                    String.format("★ %.1f (%d)", profile.ratingAvg, profile.ratingCount)
                                binding.tvProfileSummary.text = buildSummaryText(user, profile)

                                isBindingToggle = true
                                binding.switchAvailability.isChecked = profile.isAvailable
                                isBindingToggle = false
                                binding.tvAvailabilityTitle.text = getString(
                                    if (profile.isAvailable) R.string.provider_online else R.string.provider_offline
                                )

                                activeEditBinding?.let { bindDialogAvatar(it, user) }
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
                    mainActivity.providerViewModel.servicesState.collect { state ->
                        if (state is UiState.Success) {
                            allServices = state.data
                            activeEditBinding?.let { updateSelectedServicesLabel(it) }
                        }
                    }
                }
                launch {
                    mainActivity.providerViewModel.isBusy.collect { busy ->
                        activeEditBinding?.let {
                            it.btnSave.isEnabled = !busy
                            it.progressDialog.visibility = if (busy) View.VISIBLE else View.GONE
                        }
                    }
                }
            }
        }
    }

    private fun buildSummaryText(user: User, profile: ProviderProfile): String {
        val parts = mutableListOf<String>()
        if (user.phone.isNotBlank()) parts.add(user.phone)
        if (profile.skills.isNotEmpty()) parts.add("${profile.skills.size} kỹ năng")
        if (profile.serviceIds.isNotEmpty()) parts.add("${profile.serviceIds.size} dịch vụ")
        return if (parts.isNotEmpty()) {
            parts.joinToString(" · ")
        } else {
            "Họ tên, SĐT, giới thiệu, kỹ năng & dịch vụ"
        }
    }

    private fun showEditProviderProfileDialog() {
        val user = currentUser
        val profile = currentProfile
        if (user == null || profile == null) {
            Toast.makeText(requireContext(), "Đang tải hồ sơ, vui lòng thử lại.", Toast.LENGTH_SHORT).show()
            mainActivity.providerViewModel.loadProfileAndServices()
            return
        }

        val dialog = BottomSheetDialog(requireContext())
        val db = DialogEditProviderProfileBinding.inflate(layoutInflater)
        dialog.setContentView(db.root)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true

        activeEditDialog = dialog
        activeEditBinding = db
        activeSelectedServiceIds = LinkedHashSet(profile.serviceIds)

        bindDialogAvatar(db, user)
        db.tvDialogEmail.text = user.email
        db.etFullName.setText(user.fullName)
        db.etPhone.setText(user.phone)
        db.etBio.setText(profile.bio)
        db.etSkills.setText(profile.skills.joinToString(", "))
        renderSkillChips(db, profile.skills)
        updateSelectedServicesLabel(db)

        db.etSkills.doAfterTextChanged { text ->
            renderSkillChips(db, parseSkills(text?.toString().orEmpty()))
        }

        db.layoutDialogAvatarPicker.setOnClickListener {
            pickAvatarLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        db.btnSelectServices.setOnClickListener { showServicesPickerDialog(db) }
        db.btnClose.setOnClickListener { dialog.dismiss() }
        db.btnCancel.setOnClickListener { dialog.dismiss() }

        db.btnSave.setOnClickListener {
            val fullName = db.etFullName.text?.toString().orEmpty()
            val phone = db.etPhone.text?.toString().orEmpty()
            val bio = db.etBio.text?.toString().orEmpty()
            val skills = parseSkills(db.etSkills.text?.toString().orEmpty())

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
                mainActivity.providerViewModel.updateProfile(
                    fullName = fullName,
                    phone = phone,
                    bio = bio,
                    skills = skills,
                    serviceIds = activeSelectedServiceIds.toList()
                )
                dialog.dismiss()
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

    private fun bindDialogAvatar(db: DialogEditProviderProfileBinding, user: User) {
        val name = user.fullName.ifBlank { "Thợ HomeService" }
        db.tvDialogAvatarInitial.text = name.trim().firstOrNull()?.uppercase() ?: "T"
        ImageLoader.load(
            imageView = db.ivDialogAvatar,
            url = user.avatarUrl,
            fallbackRes = null,
            maxSizePx = 300,
            fallbackView = db.tvDialogAvatarInitial
        )
    }

    private fun parseSkills(raw: String): List<String> {
        return raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    private fun renderSkillChips(db: DialogEditProviderProfileBinding, skills: List<String>) {
        val ctx = requireContext()
        db.chipGroupSkillsPreview.removeAllViews()
        skills.take(8).forEach { skill ->
            val chip = Chip(ctx).apply {
                text = skill
                isCheckable = false
                isClickable = false
                setChipBackgroundColorResource(R.color.secondary_container)
                setTextColor(ContextCompat.getColor(ctx, R.color.status_completed_fg))
            }
            db.chipGroupSkillsPreview.addView(chip)
        }
    }

    private fun updateSelectedServicesLabel(db: DialogEditProviderProfileBinding) {
        db.tvSelectedServices.text = if (activeSelectedServiceIds.isEmpty()) {
            "Nhận tất cả dịch vụ đang mở"
        } else {
            val names = allServices.filter { activeSelectedServiceIds.contains(it.id) }.map { it.name }
            if (names.isNotEmpty()) {
                "Đã chọn ${names.size} dịch vụ: ${names.take(2).joinToString(", ")}" +
                    if (names.size > 2) "..." else ""
            } else {
                "Đã chọn ${activeSelectedServiceIds.size} dịch vụ"
            }
        }
    }

    private fun showServicesPickerDialog(db: DialogEditProviderProfileBinding) {
        if (allServices.isEmpty()) {
            Toast.makeText(requireContext(), "Chưa có dịch vụ nào trên hệ thống.", Toast.LENGTH_SHORT).show()
            return
        }
        val names = allServices.map { it.name }.toTypedArray()
        val checked = BooleanArray(allServices.size) { index ->
            activeSelectedServiceIds.contains(allServices[index].id)
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Chọn dịch vụ nhận làm")
            .setMultiChoiceItems(names, checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            .setNeutralButton("Nhận tất cả") { _, _ ->
                activeSelectedServiceIds.clear()
                updateSelectedServicesLabel(db)
            }
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xong") { _, _ ->
                activeSelectedServiceIds.clear()
                allServices.forEachIndexed { index, service ->
                    if (checked[index]) activeSelectedServiceIds.add(service.id)
                }
                updateSelectedServicesLabel(db)
            }
            .show()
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
                mainActivity.providerViewModel.updateAvatar(secureUrl)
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
