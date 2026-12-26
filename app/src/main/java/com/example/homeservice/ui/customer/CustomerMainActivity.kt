package com.example.homeservice.ui.customer

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.homeservice.R
import com.example.homeservice.databinding.ActivityCustomerMainBinding
import com.example.homeservice.ui.common.NotificationsActivity
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.EdgeToEdgeUtils
import com.example.homeservice.viewmodel.CustomerViewModel
import kotlinx.coroutines.launch

class CustomerMainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCustomerMainBinding
    private val customerViewModel: CustomerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCustomerMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyTopInset(binding.headerContainer)
        EdgeToEdgeUtils.applyBottomInset(binding.bottomNavContainer)

        binding.btnNotifications.setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java))
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    binding.toolbar.title = "HomeService"
                    switchFragment(CustomerHomeFragment())
                    true
                }
                R.id.nav_services -> {
                    binding.toolbar.title = "Dịch vụ"
                    switchFragment(CustomerServicesFragment())
                    true
                }
                R.id.nav_bookings -> {
                    binding.toolbar.title = "Đơn đặt của tôi"
                    switchFragment(CustomerBookingsFragment())
                    true
                }
                R.id.nav_profile -> {
                    binding.toolbar.title = "Tài khoản"
                    switchFragment(CustomerProfileFragment())
                    true
                }
                else -> false
            }
        }

        if (savedInstanceState == null) {
            if (intent.getBooleanExtra(Constants.EXTRA_OPEN_SERVICES_TAB, false)) {
                openServicesTab(null)
            } else {
                binding.bottomNav.selectedItemId = R.id.nav_home
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                customerViewModel.unreadCount.collect { count ->
                    if (count > 0) {
                        binding.tvUnreadBadge.text = if (count > 99) "99+" else count.toString()
                        binding.tvUnreadBadge.visibility = View.VISIBLE
                    } else {
                        binding.tvUnreadBadge.visibility = View.GONE
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(Constants.EXTRA_OPEN_SERVICES_TAB, false)) {
            openServicesTab(null)
        }
    }

    override fun onResume() {
        super.onResume()
        customerViewModel.refreshUnreadCount()
    }

    fun openServicesTab(categoryId: String? = null) {
        val fragment = CustomerServicesFragment.newInstance(categoryId)
        binding.toolbar.title = "Dịch vụ"
        binding.bottomNav.menu.findItem(R.id.nav_services).isChecked = true
        switchFragment(fragment)
    }

    private fun switchFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
}
