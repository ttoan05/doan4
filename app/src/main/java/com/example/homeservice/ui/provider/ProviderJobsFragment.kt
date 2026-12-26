package com.example.homeservice.ui.provider

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.R
import com.example.homeservice.data.model.Booking
import com.example.homeservice.databinding.FragmentProviderJobsBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.UiState
import kotlinx.coroutines.launch

class ProviderJobsFragment : Fragment() {

    private var _binding: FragmentProviderJobsBinding? = null
    private val binding get() = _binding!!
    private val mainActivity get() = requireActivity() as ProviderMainActivity

    private lateinit var adapter: ProviderAvailableJobAdapter
    private var allJobs: List<Booking> = emptyList()
    private var filterMode: Int = R.id.chipAll

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProviderJobsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = ProviderAvailableJobAdapter(
            currentUid = mainActivity.providerViewModel.currentUid(),
            onItemClick = { booking ->
                startActivity(Intent(requireContext(), ProviderBookingDetailActivity::class.java).apply {
                    putExtra(Constants.EXTRA_BOOKING_ID, booking.id)
                })
            },
            onAccept = { confirmAccept(it) },
            onReject = { showRejectDialog(it) }
        )

        binding.rvJobs.layoutManager = LinearLayoutManager(requireContext())
        binding.rvJobs.adapter = adapter

        binding.btnRefreshJobs.setOnClickListener { mainActivity.providerViewModel.loadAvailableJobs() }

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            filterMode = checkedIds.firstOrNull() ?: R.id.chipAll
            applyFilter()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                mainActivity.providerViewModel.availableJobsState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.layoutEmpty.visibility = View.GONE
                        }
                        is UiState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            allJobs = state.data
                            applyFilter()
                        }
                        is UiState.Empty -> {
                            binding.progressBar.visibility = View.GONE
                            allJobs = emptyList()
                            applyFilter()
                        }
                        is UiState.Error -> {
                            binding.progressBar.visibility = View.GONE
                            binding.tvJobsSummary.text = "Không tải được danh sách"
                            binding.tvEmpty.text = state.message
                            binding.layoutEmpty.visibility = View.VISIBLE
                            adapter.submitList(emptyList())
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        mainActivity.providerViewModel.loadAvailableJobs()
    }

    private fun applyFilter() {
        val uid = mainActivity.providerViewModel.currentUid()
        val filtered = when (filterMode) {
            R.id.chipDirect -> allJobs.filter { !uid.isNullOrBlank() && it.preferredProviderId == uid }
            R.id.chipOpen -> allJobs.filter { it.preferredProviderId.isNullOrBlank() }
            else -> allJobs
        }
        val directCount = allJobs.count { !uid.isNullOrBlank() && it.preferredProviderId == uid }
        binding.tvJobsSummary.text = "${allJobs.size} việc đang chờ · $directCount đặt trực tiếp"

        adapter.submitList(filtered)
        if (filtered.isEmpty()) {
            binding.layoutEmpty.visibility = View.VISIBLE
            binding.tvEmpty.text = when (filterMode) {
                R.id.chipDirect -> "Chưa có yêu cầu đặt trực tiếp cho bạn."
                R.id.chipOpen -> "Chưa có việc chung nào đang mở."
                else -> "Khi có khách đặt dịch vụ phù hợp, đơn sẽ xuất hiện ngay tại đây."
            }
        } else {
            binding.layoutEmpty.visibility = View.GONE
        }
    }

    private fun confirmAccept(booking: Booking) {
        AlertDialog.Builder(requireContext())
            .setTitle("Nhận công việc")
            .setMessage("Xác nhận nhận đơn \"${booking.serviceName}\" của khách ${booking.customerName}?")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Nhận việc") { _, _ ->
                mainActivity.providerViewModel.acceptBooking(booking.id)
            }
            .show()
    }

    private fun showRejectDialog(booking: Booking) {
        val input = EditText(requireContext()).apply {
            hint = "Nhập lý do từ chối (tùy chọn)"
            setPadding(48, 32, 48, 24)
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Từ chối yêu cầu")
            .setView(input)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Từ chối") { _, _ ->
                mainActivity.providerViewModel.rejectBooking(booking.id, input.text.toString())
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
