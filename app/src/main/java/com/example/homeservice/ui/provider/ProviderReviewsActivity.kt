package com.example.homeservice.ui.provider

import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.databinding.ActivityProviderReviewsBinding
import com.example.homeservice.ui.customer.ReviewAdapter
import com.example.homeservice.utils.EdgeToEdgeUtils
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.ProviderViewModel
import kotlinx.coroutines.launch

class ProviderReviewsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProviderReviewsBinding
    private val viewModel: ProviderViewModel by viewModels()
    private lateinit var adapter: ReviewAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProviderReviewsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = ReviewAdapter()
        binding.rvReviews.layoutManager = LinearLayoutManager(this)
        binding.rvReviews.adapter = adapter

        observeReviews()
        viewModel.loadReviews()
    }

    private fun observeReviews() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.reviewsState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.layoutEmpty.visibility = View.GONE
                        }
                        is UiState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            binding.layoutEmpty.visibility = View.GONE
                            val list = state.data
                            val avg = list.map { it.rating }.average()
                            binding.tvRatingScore.text = String.format("%.1f", avg)
                            binding.tvTotalReviews.text = "${list.size} đánh giá từ khách hàng"
                            adapter.submitList(list)
                        }
                        is UiState.Empty -> {
                            binding.progressBar.visibility = View.GONE
                            binding.tvRatingScore.text = "0.0"
                            binding.tvTotalReviews.text = "0 đánh giá"
                            binding.layoutEmpty.visibility = View.VISIBLE
                            adapter.submitList(emptyList())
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
}
