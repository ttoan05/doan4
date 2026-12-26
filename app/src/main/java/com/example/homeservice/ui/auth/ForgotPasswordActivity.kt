package com.example.homeservice.ui.auth

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.homeservice.R
import com.example.homeservice.databinding.ActivityForgotPasswordBinding
import com.example.homeservice.utils.UiState
import com.example.homeservice.utils.Validators
import com.example.homeservice.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

class ForgotPasswordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityForgotPasswordBinding
    private val viewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityForgotPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applySystemBarsPadding(binding.root, includeIme = true)

        binding.btnSendReset.setOnClickListener {
            val email = binding.etEmail.text?.toString().orEmpty()
            binding.tilEmail.error = null
            if (!Validators.isValidEmail(email)) {
                binding.tilEmail.error = "Email không hợp lệ"
                return@setOnClickListener
            }
            binding.tvMessage.visibility = View.GONE
            viewModel.sendPasswordReset(email)
        }

        binding.tvBackToLogin.setOnClickListener {
            finish()
        }

        observeState()
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.resetPasswordState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.btnSendReset.isEnabled = false
                        }
                        is UiState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            binding.btnSendReset.isEnabled = true
                            binding.tvMessage.setTextColor(
                                ContextCompat.getColor(this@ForgotPasswordActivity, R.color.secondary)
                            )
                            binding.tvMessage.text =
                                "Đã gửi liên kết đặt lại mật khẩu. Vui lòng kiểm tra hộp thư email."
                            binding.tvMessage.visibility = View.VISIBLE
                            viewModel.resetForgotPasswordState()
                        }
                        is UiState.Error -> {
                            binding.progressBar.visibility = View.GONE
                            binding.btnSendReset.isEnabled = true
                            binding.tvMessage.setTextColor(
                                ContextCompat.getColor(this@ForgotPasswordActivity, R.color.error)
                            )
                            binding.tvMessage.text = state.message
                            binding.tvMessage.visibility = View.VISIBLE
                        }
                        else -> {
                            binding.progressBar.visibility = View.GONE
                            binding.btnSendReset.isEnabled = true
                        }
                    }
                }
            }
        }
    }
}
