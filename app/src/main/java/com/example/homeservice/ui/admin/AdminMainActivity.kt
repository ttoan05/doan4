package com.example.homeservice.ui.admin

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.homeservice.R
import com.example.homeservice.databinding.ActivityAdminMainBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.EdgeToEdgeUtils
import com.example.homeservice.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

class AdminMainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminMainBinding
    val adminViewModel: AdminViewModel by viewModels()

    var adminFullName: String = "Admin"
        private set
    var adminEmail: String = ""
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyTopInset(binding.headerContainer)
        EdgeToEdgeUtils.applyBottomInset(binding.bottomNavContainer)

        adminFullName = intent.getStringExtra(Constants.EXTRA_FULL_NAME).orEmpty().ifBlank { "Admin" }
        adminEmail = intent.getStringExtra(Constants.EXTRA_EMAIL).orEmpty()

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.admin_nav_dashboard -> {
                    binding.toolbar.title = "Tổng quan"
                    switchFragment(AdminDashboardFragment())
                    true
                }
                R.id.admin_nav_providers -> {
                    binding.toolbar.title = "Kiểm duyệt thợ"
                    switchFragment(AdminProvidersFragment())
                    true
                }
                R.id.admin_nav_users -> {
                    binding.toolbar.title = "Người dùng"
                    switchFragment(AdminUsersFragment())
                    true
                }
                R.id.admin_nav_bookings -> {
                    binding.toolbar.title = "Quản lý đơn đặt"
                    switchFragment(AdminBookingsFragment())
                    true
                }
                R.id.admin_nav_manage -> {
                    binding.toolbar.title = "Quản lý hệ thống"
                    switchFragment(AdminManageFragment())
                    true
                }
                else -> false
            }
        }

        if (savedInstanceState == null) {
            binding.bottomNav.selectedItemId = R.id.admin_nav_dashboard
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                adminViewModel.actionMessage.collect { event ->
                    event?.let { (success, message) ->
                        Toast.makeText(
                            this@AdminMainActivity,
                            message,
                            if (success) Toast.LENGTH_SHORT else Toast.LENGTH_LONG
                        ).show()
                        adminViewModel.clearActionMessage()
                    }
                }
            }
        }
    }

    fun updateAdminDisplayInfo(fullName: String, email: String) {
        adminFullName = fullName.ifBlank { "Admin" }
        if (email.isNotBlank()) adminEmail = email
    }

    fun openTab(tabId: Int) {
        binding.bottomNav.selectedItemId = tabId
    }

    private fun switchFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
}
