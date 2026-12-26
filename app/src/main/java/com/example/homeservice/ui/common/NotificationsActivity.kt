package com.example.homeservice.ui.common

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.databinding.ActivityNotificationsBinding
import com.example.homeservice.ui.customer.BookingDetailActivity
import com.example.homeservice.ui.customer.NotificationAdapter
import com.example.homeservice.ui.provider.ProviderBookingDetailActivity
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.CustomerViewModel
import kotlinx.coroutines.launch

class NotificationsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNotificationsBinding
    private val viewModel: CustomerViewModel by viewModels()
    private lateinit var adapter: NotificationAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNotificationsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.btnMarkAllRead.setOnClickListener { viewModel.markAllNotificationsRead() }

        val isProvider = intent.getStringExtra(Constants.EXTRA_ROLE) == Constants.ROLE_PROVIDER
        adapter = NotificationAdapter { item ->
            if (!item.isRead) {
                viewModel.markNotificationRead(item.id)
            }
            if (item.targetType == "BOOKING" && item.targetId.isNotBlank()) {
                val targetClass = if (isProvider) {
                    ProviderBookingDetailActivity::class.java
                } else {
                    BookingDetailActivity::class.java
                }
                startActivity(Intent(this, targetClass).apply {
                    putExtra(Constants.EXTRA_BOOKING_ID, item.targetId)
                })
            }
        }

        binding.rvNotifications.layoutManager = LinearLayoutManager(this)
        binding.rvNotifications.adapter = adapter

        observeData()
        viewModel.loadNotifications()
    }

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.notificationsState.collect { state ->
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
        }
    }
}
