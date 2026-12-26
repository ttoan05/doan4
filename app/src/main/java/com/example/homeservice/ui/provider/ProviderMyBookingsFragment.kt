package com.example.homeservice.ui.provider

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.R
import com.example.homeservice.data.model.Booking
import com.example.homeservice.databinding.FragmentProviderMyBookingsBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.UiState
import kotlinx.coroutines.launch

class ProviderMyBookingsFragment : Fragment() {

    private var _binding: FragmentProviderMyBookingsBinding? = null
    private val binding get() = _binding!!
    private val mainActivity get() = requireActivity() as ProviderMainActivity

    private lateinit var adapter: ProviderMyBookingAdapter
    private var allBookings: List<Booking> = emptyList()
    private var filterMode: Int = R.id.chipAll

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProviderMyBookingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = ProviderMyBookingAdapter(
            onItemClick = { booking ->
                startActivity(Intent(requireContext(), ProviderBookingDetailActivity::class.java).apply {
                    putExtra(Constants.EXTRA_BOOKING_ID, booking.id)
                })
            },
            onStart = { booking ->
                AlertDialog.Builder(requireContext())
                    .setTitle("Bắt đầu công việc")
                    .setMessage("Xác nhận bạn đã đến nơi và bắt đầu thực hiện \"${booking.serviceName}\"?")
                    .setNegativeButton("Chưa", null)
                    .setPositiveButton("Bắt đầu") { _, _ ->
                        mainActivity.providerViewModel.startBooking(booking.id)
                    }
                    .show()
            },
            onRequestComplete = { booking ->
                AlertDialog.Builder(requireContext())
                    .setTitle("Báo hoàn thành")
                    .setMessage("Gửi thông báo để khách hàng xác nhận hoàn thành \"${booking.serviceName}\"?")
                    .setNegativeButton("Chưa", null)
                    .setPositiveButton("Gửi xác nhận") { _, _ ->
                        mainActivity.providerViewModel.requestCompletion(booking.id)
                    }
                    .show()
            }
        )

        binding.rvMyBookings.layoutManager = LinearLayoutManager(requireContext())
        binding.rvMyBookings.adapter = adapter

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            filterMode = checkedIds.firstOrNull() ?: R.id.chipAll
            applyFilter()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                mainActivity.providerViewModel.myBookingsState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.layoutEmpty.visibility = View.GONE
                        }
                        is UiState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            allBookings = state.data
                            applyFilter()
                        }
                        is UiState.Empty -> {
                            binding.progressBar.visibility = View.GONE
                            allBookings = emptyList()
                            applyFilter()
                        }
                        is UiState.Error -> {
                            binding.progressBar.visibility = View.GONE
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
        mainActivity.providerViewModel.loadMyBookings()
    }

    private fun applyFilter() {
        val filtered = when (filterMode) {
            R.id.chipAccepted -> allBookings.filter { it.status == Constants.BOOKING_ACCEPTED }
            R.id.chipInProgress -> allBookings.filter { it.status == Constants.BOOKING_IN_PROGRESS }
            R.id.chipCompleted -> allBookings.filter { it.status == Constants.BOOKING_COMPLETED }
            R.id.chipCancelled -> allBookings.filter {
                it.status == Constants.BOOKING_CANCELLED || it.status == Constants.BOOKING_REJECTED
            }
            else -> allBookings
        }
        adapter.submitList(filtered)
        binding.layoutEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
