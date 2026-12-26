package com.example.homeservice.ui.provider

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.R
import com.example.homeservice.data.model.Booking
import com.example.homeservice.data.repository.ProviderDashboardData
import com.example.homeservice.databinding.FragmentProviderDashboardBinding
import com.example.homeservice.ui.common.ConversationsActivity
import com.example.homeservice.ui.customer.applyBookingStatusStyle
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.ImageDefaults
import com.example.homeservice.utils.ImageLoader
import com.example.homeservice.utils.UiState
import kotlinx.coroutines.launch

class ProviderDashboardFragment : Fragment() {

    private var _binding: FragmentProviderDashboardBinding? = null
    private val binding get() = _binding!!
    private val mainActivity get() = requireActivity() as ProviderMainActivity
    private lateinit var previewAdapter: ProviderAvailableJobAdapter
    private var isBindingToggle = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProviderDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        previewAdapter = ProviderAvailableJobAdapter(
            currentUid = mainActivity.providerViewModel.currentUid(),
            onItemClick = { openBookingDetail(it.id) },
            onAccept = { confirmAccept(it) },
            onReject = { showRejectDialog(it) }
        )
        binding.rvPreviewJobs.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPreviewJobs.adapter = previewAdapter

        binding.switchOnline.setOnCheckedChangeListener { _, isChecked ->
            if (!isBindingToggle) {
                mainActivity.providerViewModel.toggleAvailability(isChecked)
            }
        }

        binding.btnRefresh.setOnClickListener { mainActivity.providerViewModel.loadDashboard() }
        binding.cardNewJobs.setOnClickListener { mainActivity.openTab(R.id.provider_nav_jobs) }
        binding.tvSeeAllJobs.setOnClickListener { mainActivity.openTab(R.id.provider_nav_jobs) }
        binding.cardActiveJobs.setOnClickListener { mainActivity.openTab(R.id.provider_nav_my_bookings) }
        binding.cardCompleted.setOnClickListener { mainActivity.openTab(R.id.provider_nav_my_bookings) }
        binding.cardRating.setOnClickListener {
            startActivity(Intent(requireContext(), ProviderReviewsActivity::class.java))
        }
        binding.rowReviews.setOnClickListener {
            startActivity(Intent(requireContext(), ProviderReviewsActivity::class.java))
        }
        binding.rowMessages.setOnClickListener {
            startActivity(Intent(requireContext(), ConversationsActivity::class.java))
        }

        ImageLoader.load(
            imageView = binding.ivHeroBanner,
            url = ImageDefaults.URL_HERO_PROVIDER,
            fallbackRes = R.drawable.img_hero_provider,
            maxSizePx = 1080
        )

        observeDashboard()
    }

    override fun onResume() {
        super.onResume()
        mainActivity.providerViewModel.loadDashboard()
    }

    private fun observeDashboard() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                mainActivity.providerViewModel.dashboardState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.tvError.visibility = View.GONE
                        }
                        is UiState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            binding.tvError.visibility = View.GONE
                            bindDashboard(state.data)
                        }
                        is UiState.Error -> {
                            binding.progressBar.visibility = View.GONE
                            binding.tvError.text = state.message
                            binding.tvError.visibility = View.VISIBLE
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun bindDashboard(data: ProviderDashboardData) {
        val displayName = data.user.fullName.ifBlank { "Thợ HomeService" }
        binding.tvGreeting.text = "Xin chào, $displayName"
        binding.tvAvatarInitial.text = displayName.trim().firstOrNull()?.uppercase() ?: "T"
        ImageLoader.load(
            imageView = binding.ivAvatar,
            url = data.user.avatarUrl,
            fallbackRes = null,
            maxSizePx = 240,
            fallbackView = binding.tvAvatarInitial
        )

        val isOnline = data.profile.isAvailable
        isBindingToggle = true
        binding.switchOnline.isChecked = isOnline
        isBindingToggle = false

        val dotColor = if (isOnline) "#4ADE80" else "#CBD5E1"
        binding.viewOnlineDot.backgroundTintList =
            ColorStateList.valueOf(android.graphics.Color.parseColor(dotColor))
        binding.tvOnlineStatus.text =
            getString(if (isOnline) R.string.provider_online else R.string.provider_offline)
        binding.tvAvailabilityHint.text = if (isOnline) {
            "Khách hàng có thể tìm thấy và đặt lịch bạn"
        } else {
            "Bật Sẵn sàng để xuất hiện trước khách hàng"
        }

        binding.tvTotalEarnings.text = FormatUtils.formatCurrency(data.totalEarnings)
        binding.tvNewJobsCount.text = data.availableJobs.size.toString()
        binding.tvDirectBadge.text = "${data.directRequestCount} đặt trực tiếp bạn"
        binding.tvActiveJobsCount.text = (data.acceptedCount + data.inProgressCount).toString()
        binding.tvActiveSub.text = "${data.acceptedCount} đã nhận · ${data.inProgressCount} đang làm"
        binding.tvCompletedCount.text = data.completedCount.toString()
        binding.tvRatingAvg.text = String.format("%.1f", data.ratingAvg)
        binding.tvRatingCount.text = "${data.ratingCount} đánh giá khách hàng"

        // Spotlight first active booking (IN_PROGRESS prioritized over ACCEPTED)
        val spotlight = data.myBookings.firstOrNull { it.status == Constants.BOOKING_IN_PROGRESS }
            ?: data.myBookings.firstOrNull { it.status == Constants.BOOKING_ACCEPTED }

        if (spotlight != null) {
            binding.sectionActiveSpotlight.visibility = View.VISIBLE
            binding.tvSpotlightService.text = spotlight.serviceName
            applyBookingStatusStyle(
                binding.tvSpotlightStatus,
                spotlight.status,
                spotlight.completionRequested
            )
            binding.tvSpotlightCustomer.text =
                "Khách: ${spotlight.customerName.ifBlank { "Khách hàng" }} • ${FormatUtils.formatTimestamp(spotlight.scheduledAt)}"
            binding.tvSpotlightAddress.text = spotlight.addressSnapshot.fullAddress
            val openDetail = View.OnClickListener { openBookingDetail(spotlight.id) }
            binding.cardSpotlight.setOnClickListener(openDetail)
            binding.btnSpotlightOpen.setOnClickListener(openDetail)
        } else {
            binding.sectionActiveSpotlight.visibility = View.GONE
        }

        // Preview up to 3 available jobs
        val preview = data.availableJobs.take(3)
        if (preview.isEmpty()) {
            binding.cardEmptyJobs.visibility = View.VISIBLE
            binding.rvPreviewJobs.visibility = View.GONE
        } else {
            binding.cardEmptyJobs.visibility = View.GONE
            binding.rvPreviewJobs.visibility = View.VISIBLE
            previewAdapter.submitList(preview)
        }
    }

    private fun confirmAccept(booking: Booking) {
        AlertDialog.Builder(requireContext())
            .setTitle("Nhận công việc")
            .setMessage("Bạn muốn nhận đơn \"${booking.serviceName}\" của khách ${booking.customerName}?")
            .setNegativeButton("Để sau", null)
            .setPositiveButton("Nhận việc") { _, _ ->
                mainActivity.providerViewModel.acceptBooking(booking.id)
            }
            .show()
    }

    private fun showRejectDialog(booking: Booking) {
        val input = EditText(requireContext()).apply {
            hint = "Lý do từ chối (VD: Bận lịch, ngoài khu vực...)"
            setPadding(48, 32, 48, 24)
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Từ chối yêu cầu")
            .setMessage("Đơn \"${booking.serviceName}\" được khách đặt trực tiếp cho bạn.")
            .setView(input)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Từ chối") { _, _ ->
                mainActivity.providerViewModel.rejectBooking(booking.id, input.text.toString())
            }
            .show()
    }

    private fun openBookingDetail(bookingId: String) {
        startActivity(Intent(requireContext(), ProviderBookingDetailActivity::class.java).apply {
            putExtra(Constants.EXTRA_BOOKING_ID, bookingId)
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
