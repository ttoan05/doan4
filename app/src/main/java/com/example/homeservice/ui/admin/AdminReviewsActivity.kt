package com.example.homeservice.ui.admin

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.databinding.ActivityAdminReviewsBinding
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

class AdminReviewsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminReviewsBinding
    private val viewModel: AdminViewModel by viewModels()
    private lateinit var adapter: AdminReviewAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminReviewsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = AdminReviewAdapter { review ->
            AlertDialog.Builder(this)
                .setTitle("Xóa đánh giá?")
                .setMessage("Xóa đánh giá của ${review.customerName} (${review.rating}★)?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa") { _, _ -> viewModel.deleteReview(review) }
                .show()
        }
        binding.rvReviews.layoutManager = LinearLayoutManager(this)
        binding.rvReviews.adapter = adapter

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.reviewsState.collect { state ->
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
                                binding.tvEmpty.text = "Chưa có đánh giá nào."
                                adapter.submitList(emptyList())
                            }
                            is UiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.tvEmpty.visibility = View.VISIBLE
                                binding.tvEmpty.text = state.message
                            }
                            else -> Unit
                        }
                    }
                }
                launch {
                    viewModel.actionMessage.collect { event ->
                        event?.let { (_, msg) ->
                            Toast.makeText(this@AdminReviewsActivity, msg, Toast.LENGTH_SHORT).show()
                            viewModel.clearActionMessage()
                        }
                    }
                }
            }
        }

        viewModel.loadReviews()
    }
}
