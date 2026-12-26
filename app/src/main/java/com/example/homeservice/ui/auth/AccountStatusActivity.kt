package com.example.homeservice.ui.auth

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.homeservice.databinding.ActivityAccountStatusBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

class AccountStatusActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAccountStatusBinding
    private val viewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAccountStatusBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applySystemBarsPadding(binding.root)

        binding.tvStatusTitle.text =
            intent.getStringExtra(Constants.EXTRA_STATUS_TITLE) ?: "Trạng thái tài khoản"
        binding.tvStatusMessage.text =
            intent.getStringExtra(Constants.EXTRA_STATUS_MESSAGE) ?: "Tài khoản hiện chưa thể truy cập."

        binding.btnRefresh.setOnClickListener {
            viewModel.checkSession()
        }

        binding.btnLogout.setOnClickListener {
            viewModel.logout()
            AuthNavigator.goToLogin(this)
        }

        observeSession()
    }

    private fun observeSession() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.sessionState.collect { state ->
                    when (state) {
                        is UiState.Loading -> binding.btnRefresh.isEnabled = false
                        is UiState.Success -> {
                            binding.btnRefresh.isEnabled = true
                            val session = state.data
                            if (session == null) {
                                AuthNavigator.goToLogin(this@AccountStatusActivity)
                            } else {
                                AuthNavigator.routeBySession(this@AccountStatusActivity, session)
                            }
                        }
                        is UiState.Error -> {
                            binding.btnRefresh.isEnabled = true
                            Toast.makeText(this@AccountStatusActivity, state.message, Toast.LENGTH_LONG).show()
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}
