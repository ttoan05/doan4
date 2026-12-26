package com.example.homeservice.ui.admin

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.homeservice.R
import com.example.homeservice.databinding.FragmentAdminDashboardBinding
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.ImageDefaults
import com.example.homeservice.utils.ImageLoader
import com.example.homeservice.utils.UiState
import kotlinx.coroutines.launch

class AdminDashboardFragment : Fragment() {

    private var _binding: FragmentAdminDashboardBinding? = null
    private val binding get() = _binding!!

    private val mainActivity get() = requireActivity() as AdminMainActivity

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvAdminGreeting.text = "Xin chào, ${mainActivity.adminFullName}"
        if (mainActivity.adminEmail.isNotBlank()) {
            binding.tvAdminEmail.text = mainActivity.adminEmail
        }

        binding.btnRefreshStats.setOnClickListener { mainActivity.adminViewModel.loadDashboardStats() }
        binding.cardUsers.setOnClickListener { mainActivity.openTab(R.id.admin_nav_users) }
        binding.cardPendingProviders.setOnClickListener { mainActivity.openTab(R.id.admin_nav_providers) }
        binding.cardBookings.setOnClickListener { mainActivity.openTab(R.id.admin_nav_bookings) }
        binding.cardSupport.setOnClickListener {
            startActivity(Intent(requireContext(), AdminSupportActivity::class.java))
        }
        binding.rowQuickCatalog.setOnClickListener {
            startActivity(Intent(requireContext(), AdminCatalogActivity::class.java))
        }
        binding.rowQuickPromos.setOnClickListener {
            startActivity(Intent(requireContext(), AdminPromotionsActivity::class.java))
        }
        binding.rowQuickLogs.setOnClickListener {
            startActivity(Intent(requireContext(), AdminLogsActivity::class.java))
        }

        ImageLoader.load(
            imageView = binding.ivHeroBanner,
            url = ImageDefaults.URL_HERO_ADMIN,
            fallbackRes = R.drawable.img_hero_admin,
            maxSizePx = 1080
        )

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                mainActivity.adminViewModel.dashboardState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.tvError.visibility = View.GONE
                        }
                        is UiState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            binding.tvError.visibility = View.GONE
                            val s = state.data
                            binding.tvRevenue.text = FormatUtils.formatCurrency(s.completedRevenue)
                            binding.tvTotalUsers.text = s.totalUsers.toString()
                            binding.tvUsersSub.text = "${s.totalCustomers} KH · ${s.totalProviders} Thợ"
                            binding.tvPendingProviders.text = s.pendingProviders.toString()
                            binding.tvTotalBookings.text = s.totalBookings.toString()
                            binding.tvBookingsSub.text = "${s.pendingBookings} chờ · ${s.completedBookings} xong"
                            binding.tvOpenSupport.text = (s.openComplaints + s.openReports).toString()
                            binding.tvSupportSub.text = "${s.openComplaints} KN · ${s.openReports} BC đang mở"
                            binding.tvCatalogSub.text = "${s.totalCategories} danh mục · ${s.activeServices} dịch vụ hoạt động"
                        }
                        is UiState.Error -> {
                            binding.progressBar.visibility = View.GONE
                            binding.tvError.visibility = View.VISIBLE
                            binding.tvError.text = state.message
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        mainActivity.adminViewModel.loadDashboardStats()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
