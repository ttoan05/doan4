package com.example.homeservice.ui.auth

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.homeservice.databinding.ActivityRegisterBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.SessionPrefs
import com.example.homeservice.utils.UiState
import com.example.homeservice.utils.Validators
import com.example.homeservice.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val viewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applySystemBarsPadding(binding.root, includeIme = true)

        setupClicks()
        observeState()
    }

    private fun setupClicks() {
        binding.rgRole.setOnCheckedChangeListener { _, checkedId ->
            binding.tvProviderHint.visibility =
                if (checkedId == binding.rbProvider.id) View.VISIBLE else View.GONE
        }

        binding.btnRegister.setOnClickListener {
            val fullName = binding.etFullName.text?.toString().orEmpty()
            val email = binding.etEmail.text?.toString().orEmpty()
            val phone = binding.etPhone.text?.toString().orEmpty()
            val password = binding.etPassword.text?.toString().orEmpty()
            val confirmPassword = binding.etConfirmPassword.text?.toString().orEmpty()
            val role = if (binding.rbProvider.isChecked) {
                Constants.ROLE_PROVIDER
            } else {
                Constants.ROLE_CUSTOMER
            }

            if (!validateInput(fullName, email, phone, password, confirmPassword)) {
                return@setOnClickListener
            }

            binding.tvError.visibility = View.GONE
            viewModel.register(fullName, email, phone, password, role)
        }

        binding.tvBackToLogin.setOnClickListener {
            finish()
        }
    }

    private fun validateInput(
        fullName: String,
        email: String,
        phone: String,
        password: String,
        confirmPassword: String
    ): Boolean {
        binding.tilFullName.error = null
        binding.tilEmail.error = null
        binding.tilPhone.error = null
        binding.tilPassword.error = null
        binding.tilConfirmPassword.error = null

        var valid = true
        if (!Validators.isValidName(fullName)) {
            binding.tilFullName.error = "Họ tên tối thiểu 2 ký tự"
            valid = false
        }
        if (!Validators.isValidEmail(email)) {
            binding.tilEmail.error = "Email không hợp lệ"
            valid = false
        }
        if (!Validators.isValidPhone(phone)) {
            binding.tilPhone.error = "Số điện thoại không hợp lệ (VD: 0901234567)"
            valid = false
        }
        if (!Validators.isValidPassword(password)) {
            binding.tilPassword.error = "Mật khẩu tối thiểu 6 ký tự"
            valid = false
        }
        if (confirmPassword != password) {
            binding.tilConfirmPassword.error = "Mật khẩu xác nhận không khớp"
            valid = false
        }
        return valid
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.registerState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.btnRegister.isEnabled = false
                            binding.tvError.visibility = View.GONE
                        }
                        is UiState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            binding.btnRegister.isEnabled = true
                            Toast.makeText(
                                this@RegisterActivity,
                                "Đăng ký thành công!",
                                Toast.LENGTH_SHORT
                            ).show()
                            SessionPrefs.setRememberMe(this@RegisterActivity, false)
                            viewModel.resetRegisterState()
                            AuthNavigator.routeBySession(this@RegisterActivity, state.data)
                        }
                        is UiState.Error -> {
                            binding.progressBar.visibility = View.GONE
                            binding.btnRegister.isEnabled = true
                            binding.tvError.text = state.message
                            binding.tvError.visibility = View.VISIBLE
                        }
                        else -> {
                            binding.progressBar.visibility = View.GONE
                            binding.btnRegister.isEnabled = true
                        }
                    }
                }
            }
        }
    }
}
