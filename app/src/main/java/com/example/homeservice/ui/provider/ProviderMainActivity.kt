package com.example.homeservice.ui.provider

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.homeservice.R
import com.example.homeservice.databinding.ActivityProviderMainBinding
import com.example.homeservice.ui.common.NotificationsActivity
import com.example.homeservice.utils.EdgeToEdgeUtils
import com.example.homeservice.viewmodel.ProviderViewModel
import kotlinx.coroutines.launch

class ProviderMainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProviderMainBinding
    val providerViewModel: ProviderViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProviderMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyTopInset(binding.headerContainer)
        EdgeToEdgeUtils.applyBottomInset(binding.bottomNavContainer)

        binding.btnNotifications.setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java).apply {
                putExtra(com.example.homeservice.utils.Constants.EXTRA_ROLE, com.example.homeservice.utils.Constants.ROLE_PROVIDER)
            })
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.provider_nav_home -> {
                    binding.toolbar.title = "Tổng quan thợ"
                    switchFragment(ProviderDashboardFragment())
                    true
                }
                R.id.provider_nav_jobs -> {
                    binding.toolbar.title = "Việc mới"
                    switchFragment(ProviderJobsFragment())
                    true
                }
                R.id.provider_nav_my_bookings -> {
                    binding.toolbar.title = "Lịch việc của tôi"
                    switchFragment(ProviderMyBookingsFragment())
                    true
                }
                R.id.provider_nav_profile -> {
                    binding.toolbar.title = "Hồ sơ thợ"
                    switchFragment(ProviderProfileFragment())
                    true
                }
                else -> false
            }
        }

        if (savedInstanceState == null) {
            binding.bottomNav.selectedItemId = R.id.provider_nav_home
        }

        observeGlobalState()
    }

    override fun onResume() {
        super.onResume()
        providerViewModel.refreshUnreadCount()
    }

    fun openTab(tabId: Int) {
        binding.bottomNav.selectedItemId = tabId
    }

    private fun observeGlobalState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    providerViewModel.unreadCount.collect { count ->
                        if (count > 0) {
                            binding.tvUnreadBadge.text = if (count > 99) "99+" else count.toString()
                            binding.tvUnreadBadge.visibility = View.VISIBLE
                        } else {
                            binding.tvUnreadBadge.visibility = View.GONE
                        }
                    }
                }
                launch {
                    providerViewModel.actionMessage.collect { event ->
                        event?.let { (success, message) ->
                            Toast.makeText(
                                this@ProviderMainActivity,
                                message,
                                if (success) Toast.LENGTH_SHORT else Toast.LENGTH_LONG
                            ).show()
                            providerViewModel.clearActionMessage()
                        }
                    }
                }
            }
        }
    }

    private fun switchFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
}
