package com.example.homeservice

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.homeservice.databinding.ActivityMainBinding
import com.example.homeservice.ui.auth.AuthNavigator
import com.example.homeservice.utils.EdgeToEdgeUtils
import com.example.homeservice.utils.SessionPrefs
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applySystemBarsPadding(binding.root)

        binding.tvFirebaseStatus.text = "Đang kiểm tra phiên đăng nhập..."
        if (!SessionPrefs.isRememberMe(this)) {
            viewModel.logout()
            AuthNavigator.goToLogin(this)
            return
        }
        observeSession()
        viewModel.checkSession()
    }

    private fun observeSession() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.sessionState.collect { state ->
                    when (state) {
                        is UiState.Success -> {
                            val session = state.data
                            if (session == null) {
                                AuthNavigator.goToLogin(this@MainActivity)
                            } else {
                                AuthNavigator.routeBySession(this@MainActivity, session)
                            }
                        }
                        is UiState.Error -> {
                            Toast.makeText(this@MainActivity, state.message, Toast.LENGTH_LONG).show()
                            AuthNavigator.goToLogin(this@MainActivity)
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}
