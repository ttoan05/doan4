package com.example.homeservice.ui.customer

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.data.model.Booking
import com.example.homeservice.databinding.FragmentCustomerBookingsBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.BookingViewModel
import kotlinx.coroutines.launch

class CustomerBookingsFragment : Fragment() {

    private var _binding: FragmentCustomerBookingsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: BookingViewModel by viewModels()

    private lateinit var bookingAdapter: BookingAdapter
    private var allBookings: List<Booking> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCustomerBookingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        bookingAdapter = BookingAdapter { booking ->
            startActivity(Intent(requireContext(), BookingDetailActivity::class.java).apply {
                putExtra(Constants.EXTRA_BOOKING_ID, booking.id)
            })
        }
        binding.rvBookings.layoutManager = LinearLayoutManager(requireContext())
        binding.rvBookings.adapter = bookingAdapter

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, _ -> applyFilter() }
        observeBookings()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadCustomerBookings()
    }

    private fun observeBookings() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.bookingsState.collect { state ->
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
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun applyFilter() {
        val filtered = when {
            binding.chipActive.isChecked -> allBookings.filter {
                it.status == Constants.BOOKING_PENDING ||
                    it.status == Constants.BOOKING_ACCEPTED ||
                    it.status == Constants.BOOKING_IN_PROGRESS
            }
            binding.chipCompleted.isChecked -> allBookings.filter {
                it.status == Constants.BOOKING_COMPLETED
            }
            binding.chipCancelled.isChecked -> allBookings.filter {
                it.status == Constants.BOOKING_CANCELLED || it.status == Constants.BOOKING_REJECTED
            }
            else -> allBookings
        }
        bookingAdapter.submitList(filtered)
        binding.layoutEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
